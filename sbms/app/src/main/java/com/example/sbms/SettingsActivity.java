package com.example.sbms;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.sbms.api.ApiClient;
import com.example.sbms.api.ApiService;
import com.example.sbms.utils.LanguageHelper;
import com.example.sbms.utils.PreferencesManager;
import com.example.sbms.utils.ThemeHelper;

import java.util.HashMap;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class SettingsActivity extends AppCompatActivity {

    private RadioGroup rgLanguage, rgTheme;
    private RadioButton rbEnglish, rbSwahili, rbLight, rbDark;
    private EditText etBusinessName, etBusinessCategory;
    private Button btnSaveChanges, btnDeleteAccount, btnLogout;
    private PreferencesManager prefsManager;
    private ApiService apiService;
    private Long businessId;

    @Override
    protected void attachBaseContext(Context newBase) {
        PreferencesManager prefs = new PreferencesManager(newBase);
        String language = prefs.getLanguage();
        Context context = LanguageHelper.setLocale(newBase, language);
        super.attachBaseContext(context);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        prefsManager = new PreferencesManager(this);
        ThemeHelper.applyTheme(prefsManager.getTheme());
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        initializeViews();
        loadCurrentSettings();
        setupListeners();

        businessId = prefsManager.getBusinessId();
        apiService = ApiClient.getRetrofitInstance().create(ApiService.class);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(R.string.settings);
        }
    }

    private void initializeViews() {
        // Language
        rgLanguage = findViewById(R.id.rgLanguage);
        rbEnglish = findViewById(R.id.rbEnglish);
        rbSwahili = findViewById(R.id.rbSwahili);

        // Theme
        rgTheme = findViewById(R.id.rgTheme);
        rbLight = findViewById(R.id.rbLight);
        rbDark = findViewById(R.id.rbDark);

        // Business settings
        etBusinessName = findViewById(R.id.etBusinessName);
        etBusinessCategory = findViewById(R.id.etBusinessCategory);
        btnSaveChanges = findViewById(R.id.btnSaveChanges);

        // Danger zone
        btnDeleteAccount = findViewById(R.id.btnDeleteAccount);
        btnLogout = findViewById(R.id.btnLogout);
    }

    private void loadCurrentSettings() {
        // Set current language
        String currentLanguage = prefsManager.getLanguage();
        if ("sw".equals(currentLanguage)) {
            rbSwahili.setChecked(true);
        } else {
            rbEnglish.setChecked(true);
        }

        // Set current theme
        String currentTheme = prefsManager.getTheme();
        if ("dark".equals(currentTheme)) {
            rbDark.setChecked(true);
        } else {
            rbLight.setChecked(true);
        }

        // Load business info
        etBusinessName.setText(prefsManager.getBusinessName());
        etBusinessCategory.setText(prefsManager.getBusinessCategory());
    }

    private void setupListeners() {
        // Language change listeners
        rbEnglish.setOnClickListener(v -> changeLanguage("en"));
        rbSwahili.setOnClickListener(v -> changeLanguage("sw"));

        // Theme change listeners
        rbLight.setOnClickListener(v -> changeTheme("light"));
        rbDark.setOnClickListener(v -> changeTheme("dark"));

        // Save business changes
        btnSaveChanges.setOnClickListener(v -> saveBusinessChanges());

        // Delete account
        btnDeleteAccount.setOnClickListener(v -> confirmDeleteAccount());

        // Logout
        btnLogout.setOnClickListener(v -> logout());
    }

    private void changeLanguage(String language) {
        String currentLanguage = prefsManager.getLanguage();
        if (!currentLanguage.equals(language)) {
            prefsManager.setLanguage(language);
            Toast.makeText(this, R.string.language_changed, Toast.LENGTH_SHORT).show();

            // Restart activity to apply language
            recreate();
        }
    }

    private void changeTheme(String theme) {
        String currentTheme = prefsManager.getTheme();
        if (!currentTheme.equals(theme)) {
            prefsManager.setTheme(theme);
            ThemeHelper.applyTheme(theme);
            Toast.makeText(this, R.string.theme_changed, Toast.LENGTH_SHORT).show();

            // Restart activity to apply theme
            recreate();
        }
    }

    private void saveBusinessChanges() {
        String newBusinessName = etBusinessName.getText().toString().trim();
        String newCategory = etBusinessCategory.getText().toString().trim();

        if (newBusinessName.isEmpty()) {
            etBusinessName.setError(getString(R.string.error_business_name_required));
            return;
        }

        if (newCategory.isEmpty()) {
            etBusinessCategory.setError(getString(R.string.error_category_required));
            return;
        }

        // Check if anything changed
        String currentName = prefsManager.getBusinessName();
        String currentCategory = prefsManager.getBusinessCategory();

        if (newBusinessName.equals(currentName) && newCategory.equals(currentCategory)) {
            Toast.makeText(this, R.string.no_changes_made, Toast.LENGTH_SHORT).show();
            return;
        }

        // Update via API
        Map<String, String> request = new HashMap<>();
        request.put("businessName", newBusinessName);
        request.put("businessCategory", newCategory);

        apiService.updateBusinessInfo(businessId, request).enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                if (response.isSuccessful()) {
                    // Update local preferences
                    prefsManager.setBusinessName(newBusinessName);
                    prefsManager.setBusinessCategory(newCategory);

                    Toast.makeText(SettingsActivity.this,
                            getString(R.string.business_info_updated),
                            Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(SettingsActivity.this,
                            getString(R.string.error_updating_business_info),
                            Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                Toast.makeText(SettingsActivity.this,
                        getString(R.string.error_network) + ": " + t.getMessage(),
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void confirmDeleteAccount() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.delete_account)
                .setMessage(R.string.confirm_delete_account)
                .setPositiveButton(R.string.delete, (dialog, which) -> deleteAccount())
                .setNegativeButton(R.string.cancel, null)
                .setIcon(android.R.drawable.ic_dialog_alert)
                .show();
    }

    private void deleteAccount() {
        apiService.deleteBusinessAccount(businessId).enqueue(new Callback<Map<String, String>>() {
            @Override
            public void onResponse(Call<Map<String, String>> call, Response<Map<String, String>> response) {
                if (response.isSuccessful()) {
                    Toast.makeText(SettingsActivity.this,
                            getString(R.string.account_deleted),
                            Toast.LENGTH_SHORT).show();

                    // Clear all data and go to login
                    prefsManager.clearAll();
                    navigateToLogin();
                } else {
                    Toast.makeText(SettingsActivity.this,
                            getString(R.string.error_deleting_account),
                            Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<Map<String, String>> call, Throwable t) {
                Toast.makeText(SettingsActivity.this,
                        getString(R.string.error_network) + ": " + t.getMessage(),
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void logout() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.logout)
                .setMessage(R.string.confirm_logout)
                .setPositiveButton(R.string.yes, (dialog, which) -> {
                    prefsManager.clearAll();
                    navigateToLogin();
                })
                .setNegativeButton(R.string.no, null)
                .show();
    }

    private void navigateToLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return true;
    }
}