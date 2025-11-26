package com.example.sbms;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import okhttp3.OkHttpClient;
import okhttp3.logging.HttpLoggingInterceptor;
import java.util.concurrent.TimeUnit;

public class LoginActivity extends AppCompatActivity {

    private TextInputLayout tilEmail, tilPassword;
    private TextInputEditText etEmail, etPassword;
    private Button btnLogin;
    private ProgressBar progressBar;
    private TextView tvRegisterHere, tvBackToMain;

    private ApiService apiService;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        tilEmail = findViewById(R.id.tilEmail);
        tilPassword = findViewById(R.id.tilPassword);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        btnLogin = findViewById(R.id.btnLogin);
        progressBar = findViewById(R.id.progressBar);
        tvRegisterHere = findViewById(R.id.tvRegisterLink);
        tvBackToMain = findViewById(R.id.tvBackToMain);

        // Setup Retrofit
        String baseUrl = getBaseUrl();
        OkHttpClient client = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .writeTimeout(20, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .addInterceptor(new HttpLoggingInterceptor().setLevel(HttpLoggingInterceptor.Level.BODY))
                .build();

        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build();
        apiService = retrofit.create(ApiService.class);

        btnLogin.setOnClickListener(v -> handleLogin());

        // Navigation listeners
        tvRegisterHere.setOnClickListener(v -> {
            startActivity(new Intent(LoginActivity.this, RegisterActivity.class));
        });

        tvBackToMain.setOnClickListener(v -> {
            startActivity(new Intent(LoginActivity.this, MainActivity.class));
            finish();
        });
    }

    private String getBaseUrl() {
        // Detect emulator or real device
        boolean isEmulator = android.os.Build.FINGERPRINT.contains("generic")
                || android.os.Build.MODEL.contains("Emulator")
                || android.os.Build.MODEL.contains("Android SDK built for x86");

        // For emulator: use 10.0.2.2 (Android's alias for host machine)
        // For physical device: use your laptop's LAN IP (10.1.7.186)
        String host;
        if (isEmulator) {
            host = "http://10.0.2.2:5000";
        } else {
            host = "http://10.1.7.186:5000";
        }

        // Retrofit base URL must end with a trailing slash
        if (!host.endsWith("/")) {
            host = host + "/";
        }

        // Your Flask endpoints are /api/chat, /api/health, etc.
        // So final base URL is e.g. http://10.1.7.186:5000/api/
        return host + "api/";
    }

    private void handleLogin() {
        tilEmail.setError(null);
        tilPassword.setError(null);

        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString().trim();

        boolean valid = true;
        if (TextUtils.isEmpty(email)) { tilEmail.setError("Required"); valid=false; }
        if (TextUtils.isEmpty(password)) { tilPassword.setError("Required"); valid=false; }
        if (!valid) return;

        progressBar.setVisibility(View.VISIBLE);
        btnLogin.setEnabled(false);

        // Fixed: Now using form fields instead of JSON body to match backend @RequestParam
        apiService.loginBusiness(email, password).enqueue(new Callback<Business>() {
            @Override
            public void onResponse(Call<Business> call, Response<Business> response) {
                progressBar.setVisibility(View.GONE);
                btnLogin.setEnabled(true);

                if (response.isSuccessful() && response.body() != null) {
                    Business business = response.body();

                    // Store user data in SharedPreferences
                    SharedPreferences prefs = getSharedPreferences("user_prefs", MODE_PRIVATE);
                    SharedPreferences.Editor editor = prefs.edit();
                    editor.putLong("business_id", business.getId());
                    editor.putString("business_name", business.getBusinessName());
                    editor.putString("owner_name", business.getOwnerName());
                    editor.putString("email", business.getEmail());
                    editor.putString("phone", business.getPhone());
                    editor.putString("business_category", business.getBusinessCategory());
                    editor.putString("location", business.getLocation());
                    editor.putBoolean("is_logged_in", true);
                    editor.apply();

                    Toast.makeText(LoginActivity.this, "Login successful", Toast.LENGTH_SHORT).show();

                    // Pass user data (including id) to DashboardActivity
                    Intent intent = new Intent(LoginActivity.this, DashboardActivity.class);
                    intent.putExtra("business_id", business.getId());
                    intent.putExtra("business_name", business.getBusinessName());
                    intent.putExtra("owner_name", business.getOwnerName());
                    intent.putExtra("email", business.getEmail());
                    startActivity(intent);
                    finish();
                } else {
                    // Better error handling
                    String errorMsg = "Login failed";
                    if (response.code() == 401) {
                        errorMsg = "Invalid email or password";
                    } else {
                        errorMsg = "Login failed: " + response.code();
                    }
                    Toast.makeText(LoginActivity.this, errorMsg, Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(Call<Business> call, Throwable t) {
                progressBar.setVisibility(View.GONE);
                btnLogin.setEnabled(true);
                Toast.makeText(LoginActivity.this, "Network error: " + t.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }
}