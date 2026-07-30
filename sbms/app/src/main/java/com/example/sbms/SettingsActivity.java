package com.example.sbms;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.MenuItem;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.example.sbms.api.ApiClient;
import com.example.sbms.api.ApiService;
import com.example.sbms.utils.LanguageHelper;
import com.example.sbms.utils.PreferencesManager;
import com.example.sbms.utils.ThemeHelper;
import com.google.android.material.textfield.TextInputEditText;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class SettingsActivity extends AppCompatActivity {

    // Profile / logo
    private ImageView ivSettingsLogo;
    private TextView  tvSettingsBusinessName;
    private Button    btnLogoColor;

    // Business Info
    private TextInputEditText etBusinessName;
    private TextInputEditText etBusinessCategory;
    private Button            btnSaveBusinessInfo;

    // Security – change password
    private TextInputEditText etCurrentPassword;
    private TextInputEditText etNewPassword;
    private TextInputEditText etConfirmPassword;
    private Button            btnUpdatePassword;

    // Appearance
    private RadioGroup  rgLanguage;
    private RadioGroup  rgTheme;
    private RadioButton rbEnglish, rbSwahili;
    private RadioButton rbLight, rbDark, rbSystem;

    // Danger Zone
    private Button btnLogout;
    private Button btnDeleteAccount;

    private PreferencesManager prefsManager;
    private ApiService          apiService;
    private long                businessId = -1L;

    // ──────────────────────────────────────────────────────────────
    //  Lifecycle
    // ──────────────────────────────────────────────────────────────

    @Override
    protected void attachBaseContext(Context newBase) {
        PreferencesManager prefs = new PreferencesManager(newBase);
        Context ctx = LanguageHelper.setLocale(newBase, prefs.getLanguage());
        super.attachBaseContext(ctx);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        prefsManager = new PreferencesManager(this);
        ThemeHelper.applyTheme(prefsManager.getTheme()); // must be before super/setContentView
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        apiService = ApiClient.getRetrofitInstance().create(ApiService.class);
        businessId = getIntent().getLongExtra("business_id", prefsManager.getBusinessId());

        initViews();
        populateCurrentValues();
        setupListeners();
    }

    // ──────────────────────────────────────────────────────────────
    //  Init views
    // ──────────────────────────────────────────────────────────────

    private void initViews() {
        Toolbar toolbar = findViewById(R.id.settingsToolbar);
        if (toolbar != null) {
            setSupportActionBar(toolbar);
            if (getSupportActionBar() != null) {
                getSupportActionBar().setDisplayHomeAsUpEnabled(true);
                getSupportActionBar().setTitle(getString(R.string.settings));
            }
        }

        ivSettingsLogo         = findViewById(R.id.ivSettingsLogo);
        tvSettingsBusinessName = findViewById(R.id.tvSettingsBusinessName);
        btnLogoColor           = findViewById(R.id.btnLogoColor);

        etBusinessName      = findViewById(R.id.etBusinessName);
        etBusinessCategory  = findViewById(R.id.etBusinessCategory);
        btnSaveBusinessInfo = findViewById(R.id.btnSaveBusinessInfo);

        etCurrentPassword = findViewById(R.id.etCurrentPassword);
        etNewPassword     = findViewById(R.id.etNewPassword);
        etConfirmPassword = findViewById(R.id.etConfirmPassword);
        btnUpdatePassword = findViewById(R.id.btnUpdatePassword);

        rgLanguage = findViewById(R.id.rgLanguage);
        rgTheme    = findViewById(R.id.rgTheme);
        rbEnglish  = findViewById(R.id.rbEnglish);
        rbSwahili  = findViewById(R.id.rbSwahili);
        rbLight    = findViewById(R.id.rbLight);
        rbDark     = findViewById(R.id.rbDark);
        rbSystem   = findViewById(R.id.rbSystem);   // "Follow system" option

        btnLogout        = findViewById(R.id.btnLogout);
        btnDeleteAccount = findViewById(R.id.btnDeleteAccount);
    }

    // ──────────────────────────────────────────────────────────────
    //  Populate saved values into UI
    // ──────────────────────────────────────────────────────────────

    private void populateCurrentValues() {
        // Business name
        String name = prefsManager.getBusinessName();
        if (ivSettingsLogo != null) applyInitialsLogo(name);
        if (tvSettingsBusinessName != null) tvSettingsBusinessName.setText(name);
        if (etBusinessName != null)         etBusinessName.setText(name);
        if (etBusinessCategory != null)     etBusinessCategory.setText(prefsManager.getBusinessCategory());

        // Language radio
        if ("sw".equals(prefsManager.getLanguage())) {
            if (rbSwahili != null) rbSwahili.setChecked(true);
        } else {
            if (rbEnglish != null) rbEnglish.setChecked(true);
        }

        // Theme radio — reflects currently saved preference
        switch (prefsManager.getTheme()) {
            case ThemeHelper.THEME_DARK:
                if (rbDark   != null) rbDark.setChecked(true);
                break;
            case ThemeHelper.THEME_SYSTEM:
                if (rbSystem != null) rbSystem.setChecked(true);
                break;
            default: // light
                if (rbLight  != null) rbLight.setChecked(true);
                break;
        }
    }

    // ──────────────────────────────────────────────────────────────
    //  Listeners
    // ──────────────────────────────────────────────────────────────

    private void setupListeners() {
        // Logo upload removed: initials + color only
        if (btnLogoColor != null) btnLogoColor.setOnClickListener(v -> showLogoColorDialog());

        // Save business info
        if (btnSaveBusinessInfo != null) btnSaveBusinessInfo.setOnClickListener(v -> saveBusinessInfo());

        // Change password
        if (btnUpdatePassword != null) btnUpdatePassword.setOnClickListener(v -> changePassword());

        // ── Theme radio ────────────────────────────────────────────
        // Save immediately and call recreate() so the change applies
        // to the current screen without needing to restart the app.
        if (rgTheme != null) {
            rgTheme.setOnCheckedChangeListener((group, checkedId) -> {
                String newTheme;
                if      (checkedId == R.id.rbDark)   newTheme = ThemeHelper.THEME_DARK;
                else if (checkedId == R.id.rbSystem)  newTheme = ThemeHelper.THEME_SYSTEM;
                else                                  newTheme = ThemeHelper.THEME_LIGHT;

                prefsManager.setTheme(newTheme);
                ThemeHelper.applyTheme(newTheme);
                recreate(); // ← this is what was missing; applies theme instantly
            });
        }

        // Language radio
        if (rgLanguage != null) {
            rgLanguage.setOnCheckedChangeListener((group, checkedId) -> {
                String lang = (checkedId == R.id.rbSwahili) ? "sw" : "en";
                prefsManager.setLanguage(lang);
                recreate();
            });
        }

        // Logout
        if (btnLogout        != null) btnLogout.setOnClickListener(v -> logout());

        // Delete account
        if (btnDeleteAccount != null) btnDeleteAccount.setOnClickListener(v -> confirmDeleteAccount());
    }

    // ──────────────────────────────────────────────────────────────
    //  Business info
    // ──────────────────────────────────────────────────────────────

    private void saveBusinessInfo() {
        String name     = etBusinessName     != null ? etBusinessName.getText().toString().trim()     : "";
        String category = etBusinessCategory != null ? etBusinessCategory.getText().toString().trim() : "";

        if (TextUtils.isEmpty(name)) {
            if (etBusinessName != null) etBusinessName.setError(getString(R.string.error_business_name_required));
            return;
        }

        prefsManager.setBusinessName(name);
        prefsManager.setBusinessCategory(category);
        applyInitialsLogo(name);
        if (tvSettingsBusinessName != null) tvSettingsBusinessName.setText(name);

        if (businessId != -1L) {
            Map<String, String> body = new HashMap<>();
            body.put("businessName",     name);
            body.put("businessCategory", category);
            apiService.updateBusinessInfo(businessId, body).enqueue(new Callback<Map<String, String>>() {
                @Override public void onResponse(Call<Map<String, String>> call, Response<Map<String, String>> response) {
                    runOnUiThread(() -> Toast.makeText(SettingsActivity.this,
                            response.isSuccessful() ? getString(R.string.business_info_updated) : getString(R.string.saved_successfully),
                            Toast.LENGTH_SHORT).show());
                }
                @Override public void onFailure(Call<Map<String, String>> call, Throwable t) {
                    runOnUiThread(() -> Toast.makeText(SettingsActivity.this, getString(R.string.saved_successfully), Toast.LENGTH_SHORT).show());
                }
            });
        } else {
            Toast.makeText(this, getString(R.string.saved_successfully), Toast.LENGTH_SHORT).show();
        }
    }

    // ──────────────────────────────────────────────────────────────
    //  Change password
    // ──────────────────────────────────────────────────────────────

    private void changePassword() {
        String current = etCurrentPassword != null ? etCurrentPassword.getText().toString().trim() : "";
        String newPwd  = etNewPassword     != null ? etNewPassword.getText().toString().trim()     : "";
        String confirm = etConfirmPassword != null ? etConfirmPassword.getText().toString().trim() : "";

        // Validation
        if (TextUtils.isEmpty(current)) {
            if (etCurrentPassword != null) etCurrentPassword.setError(getString(R.string.error_password_required));
            return;
        }
        if (TextUtils.isEmpty(newPwd)) {
            if (etNewPassword != null) etNewPassword.setError(getString(R.string.error_password_required));
            return;
        }
        if (newPwd.length() < 6) {
            if (etNewPassword != null) etNewPassword.setError(getString(R.string.error_password_min_length));
            return;
        }
        if (!newPwd.equals(confirm)) {
            if (etConfirmPassword != null) etConfirmPassword.setError(getString(R.string.error_password_mismatch));
            return;
        }
        if (newPwd.equals(current)) {
            if (etNewPassword != null) etNewPassword.setError(getString(R.string.error_password_must_differ));
            return;
        }
        if (businessId == -1L) {
            Toast.makeText(this, getString(R.string.error_business_id_not_found), Toast.LENGTH_SHORT).show();
            return;
        }

        // Prevent double-tap
        if (btnUpdatePassword != null) {
            btnUpdatePassword.setEnabled(false);
            btnUpdatePassword.setText(getString(R.string.updating));
        }

        Map<String, String> body = new HashMap<>();
        body.put("currentPassword", current);
        body.put("newPassword",     newPwd);

        apiService.changePassword(businessId, body).enqueue(new Callback<Map<String, String>>() {
            @Override
            public void onResponse(Call<Map<String, String>> call, Response<Map<String, String>> response) {
                runOnUiThread(() -> {
                    if (btnUpdatePassword != null) {
                        btnUpdatePassword.setEnabled(true);
                        btnUpdatePassword.setText(getString(R.string.update_password));
                    }
                    if (response.isSuccessful()) {
                        if (etCurrentPassword != null) etCurrentPassword.setText("");
                        if (etNewPassword     != null) etNewPassword.setText("");
                        if (etConfirmPassword != null) etConfirmPassword.setText("");
                        Toast.makeText(SettingsActivity.this,
                                getString(R.string.password_updated_successfully), Toast.LENGTH_SHORT).show();
                    } else if (response.code() == 401) {
                        if (etCurrentPassword != null)
                            etCurrentPassword.setError(getString(R.string.error_incorrect_current_password));
                    } else {
                        Toast.makeText(SettingsActivity.this,
                                getString(R.string.error_generic),
                                Toast.LENGTH_SHORT).show();
                    }
                });
            }
            @Override
            public void onFailure(Call<Map<String, String>> call, Throwable t) {
                runOnUiThread(() -> {
                    if (btnUpdatePassword != null) {
                        btnUpdatePassword.setEnabled(true);
                        btnUpdatePassword.setText(getString(R.string.update_password));
                    }
                    Toast.makeText(SettingsActivity.this,
                            getString(R.string.error_network), Toast.LENGTH_LONG).show();
                    android.util.Log.e("SettingsActivity", "changePassword onFailure: " + t.getMessage());
                });
            }
        });
    }

    // ──────────────────────────────────────────────────────────────
    //  Logo
    // ──────────────────────────────────────────────────────────────

    private void applyInitialsLogo(String businessName) {
        if (ivSettingsLogo == null) return;
        String initials = getInitials(businessName);
        int start = prefsManager.getLogoColorStart();
        int end = prefsManager.getLogoColorEnd();
        ivSettingsLogo.setImageBitmap(buildInitialsBitmap(220, initials, start, end));
        ivSettingsLogo.setPadding(0, 0, 0, 0);
        ivSettingsLogo.clearColorFilter();
    }

    private String getInitials(String name) {
        if (name == null || name.trim().isEmpty()) return "SB";
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 1) {
            String p = parts[0].toUpperCase(Locale.getDefault());
            return p.length() >= 2 ? p.substring(0, 2) : p;
        }
        return parts[0].substring(0, 1).toUpperCase(Locale.getDefault())
                + parts[1].substring(0, 1).toUpperCase(Locale.getDefault());
    }

    private Bitmap buildInitialsBitmap(int sizePx, String initials, int startColor, int endColor) {
        Bitmap bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        Paint circlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        circlePaint.setShader(new LinearGradient(0, 0, sizePx, sizePx, startColor, endColor, Shader.TileMode.CLAMP));
        float r = sizePx / 2f;
        canvas.drawCircle(r, r, r, circlePaint);

        Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        textPaint.setColor(0xFFFFFFFF);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(sizePx * 0.36f);
        textPaint.setFakeBoldText(true);
        float y = r - ((textPaint.descent() + textPaint.ascent()) / 2f);
        canvas.drawText(initials, r, y, textPaint);
        return bmp;
    }

    private void showLogoColorDialog() {
        final String[] names = {"Blue Blend", "Purple Blend", "Green Blend", "Orange Blend", "Red Blend", "Dark Blend"};
        final int[] starts = {0xFF4D8BF5, 0xFF6A5AE0, 0xFF22C55E, 0xFFF59E0B, 0xFFEF4444, 0xFF334155};
        final int[] ends   = {0xFF6A5AE0, 0xFF9333EA, 0xFF06B6D4, 0xFFFB7185, 0xFFF97316, 0xFF0F172A};
        new AlertDialog.Builder(this)
                .setTitle("Choose initials color")
                .setItems(names, (d, which) -> {
                    prefsManager.setLogoColors(starts[which], ends[which]);
                    applyInitialsLogo(etBusinessName != null ? String.valueOf(etBusinessName.getText()) : prefsManager.getBusinessName());
                })
                .setNegativeButton(getString(R.string.cancel), null)
                .show();
    }

    // ──────────────────────────────────────────────────────────────
    //  Logout & Delete
    // ──────────────────────────────────────────────────────────────

    private void logout() {
        String logoUriToKeep = prefsManager.getLogoUri();
        String themeToKeep = prefsManager.getTheme();
        String languageToKeep = prefsManager.getLanguage();
        prefsManager.clearAll();
        if (themeToKeep != null) prefsManager.setTheme(themeToKeep);
        if (languageToKeep != null) prefsManager.setLanguage(languageToKeep);
        if (logoUriToKeep != null && !logoUriToKeep.isEmpty()) prefsManager.setLogoUri(logoUriToKeep);
        Toast.makeText(this, getString(R.string.logged_out), Toast.LENGTH_SHORT).show();
        Intent intent = new Intent(this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }

    private void confirmDeleteAccount() {
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.delete_account))
                .setMessage(getString(R.string.confirm_delete_account))
                .setPositiveButton(getString(R.string.delete), (dialog, which) -> deleteAccount())
                .setNegativeButton(getString(R.string.cancel), null)
                .show();
    }

    private void deleteAccount() {
        if (businessId == -1L) { logout(); return; }
        apiService.deleteBusiness(businessId).enqueue(new Callback<Void>() {
            @Override public void onResponse(Call<Void> call, Response<Void> response) {
                runOnUiThread(() -> logout());
            }
            @Override public void onFailure(Call<Void> call, Throwable t) {
                runOnUiThread(() -> Toast.makeText(SettingsActivity.this,
                        getString(R.string.error_network), Toast.LENGTH_LONG).show());
            }
        });
    }

    // ──────────────────────────────────────────────────────────────
    //  Toolbar back
    // ──────────────────────────────────────────────────────────────

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) { finish(); return true; }
        return super.onOptionsItemSelected(item);
    }
}