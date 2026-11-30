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
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.example.sbms.activity.SubshopLoginActivity;
import com.example.sbms.api.ApiClient;
import com.example.sbms.utils.SecureTokenStore;
import com.example.sbms.utils.PreferencesManager;
import com.example.sbms.model.GoogleLoginRequest;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.Task;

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
    private GoogleSignInClient googleSignInClient;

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

        apiService = ApiClient.getAuthRetrofitInstance().create(ApiService.class);

        ActivityResultLauncher<Intent> googleSignInLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(), result -> {
                    if (result.getResultCode() != RESULT_OK || result.getData() == null) {
                        android.util.Log.e("LoginActivity", "Google chooser returned resultCode=" + result.getResultCode());
                        Toast.makeText(this, "Google sign-in did not complete (" + result.getResultCode() + "). Check the Android OAuth app configuration.", Toast.LENGTH_LONG).show();
                        return;
                    }
                    try {
                        Task<GoogleSignInAccount> task = GoogleSignIn.getSignedInAccountFromIntent(result.getData());
                        GoogleSignInAccount account = task.getResult(ApiException.class);
                        if (account.getIdToken() == null || account.getIdToken().isBlank()) {
                            Toast.makeText(this, "Google did not return a sign-in token. Check the OAuth setup.", Toast.LENGTH_LONG).show();
                            return;
                        }
                        loginWithGoogle(account.getIdToken());
                    } catch (ApiException ex) {
                        android.util.Log.e("LoginActivity", "Google sign-in failed with status=" + ex.getStatusCode(), ex);
                        Toast.makeText(this, "Google sign-in failed (" + ex.getStatusCode() + "). Check the Android OAuth app configuration.", Toast.LENGTH_LONG).show();
                    }
                });

        String googleClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID;
        if (googleClientId != null && !googleClientId.isBlank()) {
            GoogleSignInOptions googleOptions = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                    .requestEmail()
                    .requestIdToken(googleClientId)
                    .build();
            googleSignInClient = GoogleSignIn.getClient(this, googleOptions);
        }

        btnLogin.setOnClickListener(v -> handleLogin());
        if (btnGoogleLoginComingSoon != null) {
            btnGoogleLoginComingSoon.setOnClickListener(v -> {
                if (googleSignInClient == null) {
                    Toast.makeText(this, "Google sign-in needs the SBMS OAuth client ID to be configured.", Toast.LENGTH_LONG).show();
                } else {
                    googleSignInLauncher.launch(googleSignInClient.getSignInIntent());
                }
            });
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
                    openBusinessSession(response.body());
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
                        "• SBMS service is available";

                Toast.makeText(LoginActivity.this, errorMsg, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void loginWithGoogle(String idToken) {
        progressBar.setVisibility(View.VISIBLE);
        btnGoogleLoginComingSoon.setEnabled(false);
        apiService.loginWithGoogle(new GoogleLoginRequest(idToken)).enqueue(new Callback<Business>() {
            @Override
            public void onResponse(Call<Business> call, Response<Business> response) {
                progressBar.setVisibility(View.GONE);
                btnGoogleLoginComingSoon.setEnabled(true);
                android.util.Log.i("LoginActivity", "Google account lookup HTTP " + response.code());
                if (response.isSuccessful() && response.body() != null) {
                    openBusinessSession(response.body());
                } else {
                    if (response.code() == 404) {
                        GoogleSignInAccount account = GoogleSignIn.getLastSignedInAccount(LoginActivity.this);
                        Intent intent = new Intent(LoginActivity.this, RegisterActivity.class);
                        intent.putExtra(RegisterActivity.EXTRA_GOOGLE_ID_TOKEN, idToken);
                        if (account != null) {
                            intent.putExtra(RegisterActivity.EXTRA_GOOGLE_EMAIL, account.getEmail());
                            intent.putExtra(RegisterActivity.EXTRA_GOOGLE_NAME, account.getDisplayName());
                        }
                        startActivity(intent);
                    } else {
                        Toast.makeText(LoginActivity.this,
                                response.code() == 401 ? "Google could not verify this account. Try again or use the other sign-in option."
                                        : "Google sign-in could not be completed.",
                                Toast.LENGTH_LONG).show();
                    }
                }
            }

            @Override
            public void onFailure(Call<Business> call, Throwable error) {
                progressBar.setVisibility(View.GONE);
                btnGoogleLoginComingSoon.setEnabled(true);
                Toast.makeText(LoginActivity.this, "Could not reach SBMS. Check your connection and try again.", Toast.LENGTH_LONG).show();
            }
        });
    }

    private void openBusinessSession(Business business) {
        if (business == null || business.getId() == null || business.getAccessToken() == null
                || business.getAccessToken().isBlank()) {
            Toast.makeText(this, "SBMS did not return a valid session. Please try again.", Toast.LENGTH_LONG).show();
            return;
        }
        new PreferencesManager(this).clearSubshopSession();
        SharedPreferences prefs = getSharedPreferences("user_prefs", MODE_PRIVATE);
        prefs.edit()
                .putLong("business_id", business.getId())
                .putString("business_name", business.getBusinessName())
                .putString("owner_name", business.getOwnerName())
                .putString("email", business.getEmail())
                .putString("phone", business.getPhone())
                .putString("business_category", business.getBusinessCategory())
                .putString("location", business.getLocation())
                .putBoolean("is_logged_in", true)
                .apply();
        SecureTokenStore.setToken("owner", business.getAccessToken());

        Intent intent = new Intent(this, DashboardActivity.class);
        intent.putExtra("business_id", business.getId());
        intent.putExtra("business_name", business.getBusinessName());
        intent.putExtra("owner_name", business.getOwnerName());
        intent.putExtra("email", business.getEmail());
        startActivity(intent);
        finish();
    }
}
