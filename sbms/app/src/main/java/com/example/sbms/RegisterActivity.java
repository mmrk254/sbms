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

import com.example.sbms.utils.PreferencesManager;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class RegisterActivity extends AppCompatActivity {

    private TextInputLayout tilBusinessName, tilOwnerName, tilEmail, tilPhone,
            tilCategory, tilLocation, tilPassword, tilConfirmPassword;
    private TextInputEditText etBusinessName, etOwnerName, etEmail, etPhone,
            etLocation, etPassword, etConfirmPassword;
    private AutoCompleteTextView actvCategory;
    private CheckBox cbTerms;
    private Button btnRegister, btnGoogleRegisterComingSoon;
    private ProgressBar progressBar;
    private TextView tvSignIn, tvBackToMain, tvTermsLink, tvPrivacyLink;

    private String[] businessCategories = {
            "Retail & E-commerce", "Food & Beverage", "Technology & Software",
            "Healthcare & Medical", "Education & Training", "Finance & Banking",
            "Real Estate", "Manufacturing", "Agriculture & Farming",
            "Transportation & Logistics", "Entertainment & Media", "Professional Services",
            "Construction & Engineering", "Beauty & Wellness", "Sports & Fitness", "Other"
    };

    private ApiService apiService;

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

        // Underline the sign in link
        tvSignIn.setPaintFlags(tvSignIn.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);

        // Underline terms and privacy links
        tvTermsLink.setPaintFlags(tvTermsLink.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
        tvPrivacyLink.setPaintFlags(tvPrivacyLink.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);

        // Setup category dropdown
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_dropdown_item_1line, businessCategories);
        actvCategory.setAdapter(adapter);

        // Setup Retrofit
        String baseUrl = getBaseUrl();
        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(baseUrl)
                .addConverterFactory(GsonConverterFactory.create())
                .build();
        apiService = retrofit.create(ApiService.class);

        btnRegister.setOnClickListener(v -> handleRegistration());
        if (btnGoogleRegisterComingSoon != null) {
            btnGoogleRegisterComingSoon.setOnClickListener(v ->
                    Toast.makeText(RegisterActivity.this, "Google registration option coming soon", Toast.LENGTH_SHORT).show());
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

    private String getBaseUrl() {
        // Detect emulator or real device
        boolean isEmulator = android.os.Build.FINGERPRINT.contains("generic")
                || android.os.Build.MODEL.contains("Emulator")
                || android.os.Build.MODEL.contains("Android SDK built for x86");

        // Base URL should end with / for Retrofit to append endpoints correctly
        if (isEmulator) return "http://10.0.2.2:8080/api/auth/";
        else return "https://regrettable-wynter-stenographical.ngrok-free.dev/api/auth/";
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

        if (!validateForm(businessName, ownerName, email, phone, category, location, password, confirmPassword))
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

        apiService.registerBusiness(business).enqueue(new Callback<Business>() {
            @Override
            public void onResponse(Call<Business> call, Response<Business> response) {
                progressBar.setVisibility(View.GONE);
                btnRegister.setVisibility(View.VISIBLE);

                if (response.isSuccessful() && response.body() != null) {
                    Business registeredBusiness = response.body();
                    PreferencesManager preferencesManager = new PreferencesManager(RegisterActivity.this);
                    preferencesManager.clearSubshopSession();

                    // Store user data in SharedPreferences
                    SharedPreferences prefs = getSharedPreferences("user_prefs", MODE_PRIVATE);
                    SharedPreferences.Editor editor = prefs.edit();
                    editor.putLong("business_id", registeredBusiness.getId());
                    editor.putString("business_name", registeredBusiness.getBusinessName());
                    editor.putString("owner_name", registeredBusiness.getOwnerName());
                    editor.putString("email", registeredBusiness.getEmail());
                    editor.putString("phone", registeredBusiness.getPhone());
                    editor.putString("business_category", registeredBusiness.getBusinessCategory());
                    editor.putString("location", registeredBusiness.getLocation());
                    editor.putBoolean("is_logged_in", true);
                    editor.apply();

                    Toast.makeText(RegisterActivity.this, "Registration successful!", Toast.LENGTH_LONG).show();

                    // Pass user data (including id) to DashboardActivity
                    Intent intent = new Intent(RegisterActivity.this, DashboardActivity.class);
                    intent.putExtra("business_id", registeredBusiness.getId());
                    intent.putExtra("business_name", registeredBusiness.getBusinessName());
                    intent.putExtra("owner_name", registeredBusiness.getOwnerName());
                    intent.putExtra("email", registeredBusiness.getEmail());
                    startActivity(intent);
                    finish();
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
                                 String password, String confirmPassword) {
        boolean isValid = true;

        if (TextUtils.isEmpty(businessName)) { tilBusinessName.setError("Required"); isValid=false; }
        if (TextUtils.isEmpty(ownerName)) { tilOwnerName.setError("Required"); isValid=false; }
        if (TextUtils.isEmpty(email) || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) { tilEmail.setError("Invalid email"); isValid=false; }
        if (TextUtils.isEmpty(phone)) { tilPhone.setError("Required"); isValid=false; }
        if (TextUtils.isEmpty(category)) { tilCategory.setError("Required"); isValid=false; }
        if (TextUtils.isEmpty(location)) { tilLocation.setError("Required"); isValid=false; }
        if (TextUtils.isEmpty(password) || password.length() < 6) { tilPassword.setError("Min 6 characters"); isValid=false; }
        if (!password.equals(confirmPassword)) { tilConfirmPassword.setError("Passwords must match"); isValid=false; }
        if (!cbTerms.isChecked()) { Toast.makeText(this,"Please accept terms and conditions",Toast.LENGTH_SHORT).show(); isValid=false; }

        return isValid;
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