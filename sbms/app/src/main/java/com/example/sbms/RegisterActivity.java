package com.example.sbms;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.example.sbms.utils.PreferencesManager;
import com.example.sbms.api.ApiClient;
import com.example.sbms.utils.SecureTokenStore;
import com.example.sbms.model.GoogleBusinessRegistrationRequest;
import com.example.sbms.model.GoogleLoginRequest;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.Task;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class RegisterActivity extends AppCompatActivity {
    public static final String EXTRA_GOOGLE_ID_TOKEN = "google_id_token";
    public static final String EXTRA_GOOGLE_EMAIL = "google_email";
    public static final String EXTRA_GOOGLE_NAME = "google_name";

    private TextInputLayout tilBusinessName, tilOwnerName, tilEmail, tilPhone,
            tilCategory, tilLocation, tilPassword, tilConfirmPassword;
    private TextInputEditText etBusinessName, etOwnerName, etEmail, etPhone,
            etLocation, etPassword, etConfirmPassword;
    private AutoCompleteTextView actvCategory;
    private CheckBox cbTerms;
    private Button btnRegister, btnGoogleRegisterComingSoon;
    private ProgressBar progressBar;
    private TextView tvSignIn, tvBackToMain, tvTermsLink, tvPrivacyLink, tvRegisterTitle,
            tvRegisterSubtitle, tvSecuritySection;

    private String[] businessCategories = {
            "Retail & E-commerce", "Food & Beverage", "Technology & Software",
            "Healthcare & Medical", "Education & Training", "Finance & Banking",
            "Real Estate", "Manufacturing", "Agriculture & Farming",
            "Transportation & Logistics", "Entertainment & Media", "Professional Services",
            "Construction & Engineering", "Beauty & Wellness", "Sports & Fitness", "Other"
    };

    private ApiService apiService;
    private String googleIdToken;
    private GoogleSignInClient googleSignInClient;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        // Initialize views
        tilBusinessName = findViewById(R.id.tilBusinessName);
        tilOwnerName = findViewById(R.id.tilOwnerName);
        tilEmail = findViewById(R.id.tilEmail);
        tilPhone = findViewById(R.id.tilPhone);
        tilCategory = findViewById(R.id.tilCategory);
        tilLocation = findViewById(R.id.tilLocation);
        tilPassword = findViewById(R.id.tilPassword);
        tilConfirmPassword = findViewById(R.id.tilConfirmPassword);

        etBusinessName = findViewById(R.id.etBusinessName);
        etOwnerName = findViewById(R.id.etOwnerName);
        etEmail = findViewById(R.id.etEmail);
        etPhone = findViewById(R.id.etPhone);
        etLocation = findViewById(R.id.etLocation);
        etPassword = findViewById(R.id.etPassword);
        etConfirmPassword = findViewById(R.id.etConfirmPassword);

        actvCategory = findViewById(R.id.actvCategory);
        cbTerms = findViewById(R.id.cbTerms);
        btnRegister = findViewById(R.id.btnRegister);
        btnGoogleRegisterComingSoon = findViewById(R.id.btnGoogleRegisterComingSoon);
        progressBar = findViewById(R.id.progressBar);
        tvSignIn = findViewById(R.id.tvLoginLink);
        tvBackToMain = findViewById(R.id.tvBackToMain);
        tvTermsLink = findViewById(R.id.tvTermsLink);
        tvPrivacyLink = findViewById(R.id.tvPrivacyLink);
        tvRegisterTitle = findViewById(R.id.tvRegisterTitle);
        tvRegisterSubtitle = findViewById(R.id.tvRegisterSubtitle);
        tvSecuritySection = findViewById(R.id.tvSecuritySection);

        // Underline the sign in link
        tvSignIn.setPaintFlags(tvSignIn.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);

        // Underline terms and privacy links
        tvTermsLink.setPaintFlags(tvTermsLink.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
        tvPrivacyLink.setPaintFlags(tvPrivacyLink.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);

        // Setup category dropdown
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_dropdown_item_1line, businessCategories);
        actvCategory.setAdapter(adapter);

        apiService = ApiClient.getAuthRetrofitInstance().create(ApiService.class);

        googleIdToken = getIntent().getStringExtra(EXTRA_GOOGLE_ID_TOKEN);
        if (googleIdToken != null && !googleIdToken.isBlank()) {
            applyGoogleEnrollment(getIntent().getStringExtra(EXTRA_GOOGLE_EMAIL),
                    getIntent().getStringExtra(EXTRA_GOOGLE_NAME));
        }

        String googleClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID;
        if (googleClientId != null && !googleClientId.isBlank()) {
            GoogleSignInOptions googleOptions = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                    .requestEmail()
                    .requestIdToken(googleClientId)
                    .build();
            googleSignInClient = GoogleSignIn.getClient(this, googleOptions);
        }
        ActivityResultLauncher<Intent> googleRegisterLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(), result -> {
                    if (result.getResultCode() != RESULT_OK || result.getData() == null) {
                        android.util.Log.e("RegisterActivity", "Google chooser returned resultCode=" + result.getResultCode());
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
                        checkGoogleAccount(account);
                    } catch (ApiException ex) {
                        android.util.Log.e("RegisterActivity", "Google sign-in failed with status=" + ex.getStatusCode(), ex);
                        Toast.makeText(this, "Google sign-in failed (" + ex.getStatusCode() + "). Check the Android OAuth app configuration.", Toast.LENGTH_LONG).show();
                    }
                });

        btnRegister.setOnClickListener(v -> handleRegistration());
        if (btnGoogleRegisterComingSoon != null) {
            btnGoogleRegisterComingSoon.setOnClickListener(v -> {
                if (googleSignInClient == null) {
                    Toast.makeText(this, "Google sign-in needs the SBMS OAuth client ID to be configured.", Toast.LENGTH_LONG).show();
                } else {
                    googleRegisterLauncher.launch(googleSignInClient.getSignInIntent());
                }
            });
        }

        // Navigation listeners
        tvSignIn.setOnClickListener(v -> {
            startActivity(new Intent(RegisterActivity.this, LoginActivity.class));
        });

        tvTermsLink.setOnClickListener(v -> {
            startActivity(new Intent(RegisterActivity.this, TermsActivity.class));
        });

        tvPrivacyLink.setOnClickListener(v -> {
            startActivity(new Intent(RegisterActivity.this, PrivacyPolicyActivity.class));
        });

        tvBackToMain.setOnClickListener(v -> {
            startActivity(new Intent(RegisterActivity.this, MainActivity.class));
            finish();
        });
    }

    private void handleRegistration() {
        clearErrors();

        String businessName = etBusinessName.getText().toString().trim();
        String ownerName = etOwnerName.getText().toString().trim();
        String email = etEmail.getText().toString().trim();
        String phone = etPhone.getText().toString().trim();
        String category = actvCategory.getText().toString().trim();
        String location = etLocation.getText().toString().trim();
        String password = etPassword.getText().toString().trim();
        String confirmPassword = etConfirmPassword.getText().toString().trim();

        if (!validateForm(businessName, ownerName, email, phone, category, location, password, confirmPassword,
                googleIdToken != null && !googleIdToken.isBlank()))
            return;

        progressBar.setVisibility(View.VISIBLE);
        btnRegister.setVisibility(View.GONE);

        Business business = new Business();
        business.setBusinessName(businessName);
        business.setOwnerName(ownerName);
        business.setEmail(email);
        business.setPhone(phone);
        business.setBusinessCategory(category);
        business.setLocation(location);
        // Fixed: Backend expects raw password in passwordHash field, it will hash it
        business.setPasswordHash(password);

        Call<Business> registrationCall = googleIdToken != null && !googleIdToken.isBlank()
                ? apiService.registerWithGoogle(new GoogleBusinessRegistrationRequest(
                        googleIdToken, businessName, phone, category, location))
                : apiService.registerBusiness(business);
        registrationCall.enqueue(new Callback<Business>() {
            @Override
            public void onResponse(Call<Business> call, Response<Business> response) {
                progressBar.setVisibility(View.GONE);
                btnRegister.setVisibility(View.VISIBLE);

                if (response.isSuccessful() && response.body() != null) {
                    Business registeredBusiness = response.body();
                    Toast.makeText(RegisterActivity.this, "Registration successful!", Toast.LENGTH_LONG).show();
                    openBusinessSession(registeredBusiness);
                } else {
                    // Better error handling
                    String errorMsg = "Registration failed";
                    if (response.code() == 409) {
                        errorMsg = "Email already exists";
                    } else if (response.code() == 400) {
                        errorMsg = "Invalid data provided";
                    } else {
                        errorMsg = "Registration failed: " + response.code();
                    }
                    Toast.makeText(RegisterActivity.this, errorMsg, Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(Call<Business> call, Throwable t) {
                progressBar.setVisibility(View.GONE);
                btnRegister.setVisibility(View.VISIBLE);
                Toast.makeText(RegisterActivity.this, "Network error: " + t.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }

    private boolean validateForm(String businessName, String ownerName, String email,
                                 String phone, String category, String location,
                                 String password, String confirmPassword, boolean googleRegistration) {
        boolean isValid = true;

        if (TextUtils.isEmpty(businessName)) { tilBusinessName.setError("Required"); isValid=false; }
        if (TextUtils.isEmpty(ownerName)) { tilOwnerName.setError("Required"); isValid=false; }
        if (TextUtils.isEmpty(email) || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) { tilEmail.setError("Invalid email"); isValid=false; }
        if (TextUtils.isEmpty(phone)) { tilPhone.setError("Required"); isValid=false; }
        if (TextUtils.isEmpty(category)) { tilCategory.setError("Required"); isValid=false; }
        if (TextUtils.isEmpty(location)) { tilLocation.setError("Required"); isValid=false; }
        if (!googleRegistration && (TextUtils.isEmpty(password) || password.length() < 6)) { tilPassword.setError("Min 6 characters"); isValid=false; }
        if (!googleRegistration && !password.equals(confirmPassword)) { tilConfirmPassword.setError("Passwords must match"); isValid=false; }
        if (!cbTerms.isChecked()) { Toast.makeText(this,"Please accept terms and conditions",Toast.LENGTH_SHORT).show(); isValid=false; }

        return isValid;
    }

    private void checkGoogleAccount(GoogleSignInAccount account) {
        progressBar.setVisibility(View.VISIBLE);
        apiService.loginWithGoogle(new GoogleLoginRequest(account.getIdToken())).enqueue(new Callback<Business>() {
            @Override public void onResponse(Call<Business> call, Response<Business> response) {
                progressBar.setVisibility(View.GONE);
                android.util.Log.i("RegisterActivity", "Google account lookup HTTP " + response.code());
                if (response.isSuccessful() && response.body() != null) {
                    openBusinessSession(response.body());
                } else if (response.code() == 404) {
                    googleIdToken = account.getIdToken();
                    applyGoogleEnrollment(account.getEmail(), account.getDisplayName());
                } else {
                    Toast.makeText(RegisterActivity.this, "Google sign-in could not be verified. Try again.", Toast.LENGTH_LONG).show();
                }
            }
            @Override public void onFailure(Call<Business> call, Throwable error) {
                progressBar.setVisibility(View.GONE);
                android.util.Log.e("RegisterActivity", "Google account lookup request failed", error);
                Toast.makeText(RegisterActivity.this, "Could not reach SBMS. Check your connection and try again.", Toast.LENGTH_LONG).show();
            }
        });
    }

    private void applyGoogleEnrollment(String email, String ownerName) {
        if (email != null) {
            etEmail.setText(email);
            etEmail.setEnabled(false);
        }
        if (ownerName != null) etOwnerName.setText(ownerName);
        tilPassword.setVisibility(View.GONE);
        tilConfirmPassword.setVisibility(View.GONE);
        tvSecuritySection.setVisibility(View.GONE);
        btnGoogleRegisterComingSoon.setVisibility(View.GONE);
        tvRegisterTitle.setText("Set up your business");
        tvRegisterSubtitle.setText("Your Google account is verified. Add your business details to get started.");
        btnRegister.setText("Create business account");
    }

    private void openBusinessSession(Business business) {
        if (business == null || business.getId() == null || business.getAccessToken() == null
                || business.getAccessToken().isBlank()) {
            Toast.makeText(this, "SBMS did not return a valid session. Please try again.", Toast.LENGTH_LONG).show();
            return;
        }
        new PreferencesManager(this).clearSubshopSession();
        SharedPreferences.Editor editor = getSharedPreferences("user_prefs", MODE_PRIVATE).edit();
        editor.putLong("business_id", business.getId())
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

    private void clearErrors() {
        tilBusinessName.setError(null);
        tilOwnerName.setError(null);
        tilEmail.setError(null);
        tilPhone.setError(null);
        tilCategory.setError(null);
        tilLocation.setError(null);
        tilPassword.setError(null);
        tilConfirmPassword.setError(null);
    }
}
