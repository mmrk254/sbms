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

import com.example.sbms.activity.SubshopLoginActivity;
import com.example.sbms.utils.PreferencesManager;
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
    private Button btnLogin, btnGoogleLoginComingSoon;
    private ProgressBar progressBar;
    private TextView tvRegisterHere, tvBackToMain, tvForgotPassword, tvSubshopLogin;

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
        btnGoogleLoginComingSoon = findViewById(R.id.btnGoogleLoginComingSoon);
        progressBar = findViewById(R.id.progressBar);
        tvRegisterHere = findViewById(R.id.tvRegisterLink);
        tvBackToMain = findViewById(R.id.tvBackToMain);
        tvForgotPassword = findViewById(R.id.tvForgotPassword);
        tvSubshopLogin = findViewById(R.id.tvSubshopLogin);

        // Underline the register link
        tvRegisterHere.setPaintFlags(tvRegisterHere.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);

        // Setup Retrofit
        String baseUrl = getBaseUrl();

        // HTTP logging interceptor for debugging
        HttpLoggingInterceptor loggingInterceptor = new HttpLoggingInterceptor();
        loggingInterceptor.setLevel(HttpLoggingInterceptor.Level.BODY);

        OkHttpClient client = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .writeTimeout(20, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .addInterceptor(loggingInterceptor)
                .build();

        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build();

        apiService = retrofit.create(ApiService.class);

        // Log the base URL for debugging
        android.util.Log.d("LoginActivity", "Base URL: " + baseUrl);

        btnLogin.setOnClickListener(v -> handleLogin());
        if (btnGoogleLoginComingSoon != null) {
            btnGoogleLoginComingSoon.setOnClickListener(v ->
                    Toast.makeText(LoginActivity.this, "Google sign-in option coming soon", Toast.LENGTH_SHORT).show());
        }

        // Navigation listeners
        tvRegisterHere.setOnClickListener(v -> {
            startActivity(new Intent(LoginActivity.this, RegisterActivity.class));
        });

        tvBackToMain.setOnClickListener(v -> {
            startActivity(new Intent(LoginActivity.this, MainActivity.class));
            finish();
        });

        if (tvForgotPassword != null) {
            tvForgotPassword.setOnClickListener(v ->
                    Toast.makeText(LoginActivity.this, getString(R.string.forgot_password_coming_soon), Toast.LENGTH_SHORT).show());
        }
        if (tvSubshopLogin != null) {
            tvSubshopLogin.setOnClickListener(v ->
                    startActivity(new Intent(LoginActivity.this, SubshopLoginActivity.class)));
        }
    }

    /**
     * Get the base URL for API calls
     * - Emulator: Uses 10.0.2.2 (Android's alias for host machine)
     * - Physical Device: Uses ngrok URL for external access
     */
    private String getBaseUrl() {
        // Detect emulator or real device
        boolean isEmulator = android.os.Build.FINGERPRINT.contains("generic")
                || android.os.Build.MODEL.contains("Emulator")
                || android.os.Build.MODEL.contains("Android SDK built for x86");

        // Base URL should end with / for Retrofit to append endpoints correctly
        if (isEmulator) return "http://10.0.2.2:8080/api/auth/";
        else return "https://regrettable-wynter-stenographical.ngrok-free.dev/api/auth/";
    }

    /**
     * Handle login button click
     * Validates inputs and makes API call to backend
     */
    private void handleLogin() {
        // Clear previous errors
        tilEmail.setError(null);
        tilPassword.setError(null);

        // Get input values
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString().trim();

        // Validate inputs
        boolean valid = true;
        if (TextUtils.isEmpty(email)) {
            tilEmail.setError("Email is required");
            valid = false;
        }
        if (TextUtils.isEmpty(password)) {
            tilPassword.setError("Password is required");
            valid = false;
        }
        if (!valid) return;

        // Show loading state
        progressBar.setVisibility(View.VISIBLE);
        btnLogin.setEnabled(false);

        android.util.Log.d("LoginActivity", "Attempting login for: " + email);

        // Make API call using form fields (matches Flask @FormUrlEncoded)
        apiService.loginBusiness(email, password).enqueue(new Callback<Business>() {
            @Override
            public void onResponse(Call<Business> call, Response<Business> response) {
                // Hide loading state
                progressBar.setVisibility(View.GONE);
                btnLogin.setEnabled(true);

                android.util.Log.d("LoginActivity", "Response code: " + response.code());

                if (response.isSuccessful() && response.body() != null) {
                    Business business = response.body();
                    PreferencesManager preferencesManager = new PreferencesManager(LoginActivity.this);

                    android.util.Log.d("LoginActivity", "Login successful for: " + business.getBusinessName());
                    preferencesManager.clearSubshopSession();

                    // Store user data in SharedPreferences for session management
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

                    Toast.makeText(LoginActivity.this,
                            "Welcome back, " + business.getBusinessName() + "!",
                            Toast.LENGTH_SHORT).show();

                    // Navigate to Dashboard with user data
                    Intent intent = new Intent(LoginActivity.this, DashboardActivity.class);
                    intent.putExtra("business_id", business.getId());
                    intent.putExtra("business_name", business.getBusinessName());
                    intent.putExtra("owner_name", business.getOwnerName());
                    intent.putExtra("email", business.getEmail());
                    startActivity(intent);
                    finish();
                } else {
                    // Handle error responses
                    String errorMsg = "Login failed";

                    if (response.code() == 401) {
                        errorMsg = "Invalid email or password";
                    } else if (response.code() == 400) {
                        errorMsg = "Please provide both email and password";
                    } else if (response.code() == 500) {
                        errorMsg = "Server error. Please try again later";
                    } else {
                        errorMsg = "Login failed: " + response.code();
                    }

                    android.util.Log.e("LoginActivity", "Login failed: " + errorMsg);
                    Toast.makeText(LoginActivity.this, errorMsg, Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(Call<Business> call, Throwable t) {
                // Hide loading state
                progressBar.setVisibility(View.GONE);
                btnLogin.setEnabled(true);

                // Log the error
                android.util.Log.e("LoginActivity", "Network error: " + t.getMessage());
                t.printStackTrace();

                // Show user-friendly error message
                String errorMsg = "Connection error. Please check:\n" +
                        "• Internet connection\n" +
                        "• Server is running\n" +
                        "• Ngrok URL is correct";

                Toast.makeText(LoginActivity.this, errorMsg, Toast.LENGTH_LONG).show();
            }
        });
    }
}