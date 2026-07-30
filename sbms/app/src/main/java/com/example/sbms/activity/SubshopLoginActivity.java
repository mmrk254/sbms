package com.example.sbms.activity;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.example.sbms.R;
import com.example.sbms.api.ApiClient;
import com.example.sbms.api.ApiService;
import com.example.sbms.model.Employee;
import com.example.sbms.model.SubshopAccountLoginRequest;
import com.example.sbms.model.SubshopAccountLoginResponse;
import com.example.sbms.model.SubshopAccountRegisterRequest;
import com.example.sbms.utils.LanguageHelper;
import com.example.sbms.utils.PreferencesManager;
import com.example.sbms.utils.ThemeHelper;
import com.google.android.material.textfield.TextInputEditText;
import org.json.JSONObject;

import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class SubshopLoginActivity extends AppCompatActivity {

    private TextInputEditText etBusinessName, etOwnerEmail, etEmail, etPassword;
    private Button btnLogin;
    private ProgressBar progressBar;
    private TextView tvForgotPassword;

    private PreferencesManager prefsManager;
    private ApiService apiService;
    private Long businessId;

    @Override
    protected void attachBaseContext(Context newBase) {
        PreferencesManager prefs = new PreferencesManager(newBase);
        super.attachBaseContext(LanguageHelper.setLocale(newBase, prefs.getLanguage()));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        prefsManager = new PreferencesManager(this);
        ThemeHelper.applyTheme(prefsManager.getTheme());
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_subshop_login);

        // For this standalone login flow, resolve business via business name + owner email.
        // We still keep businessId for post-login navigation/session once backend returns it.
        businessId = -1L;

        Toolbar toolbar = findViewById(R.id.toolbar);
        if (toolbar != null) {
            setSupportActionBar(toolbar);
            if (getSupportActionBar() != null) {
                getSupportActionBar().setTitle("Subshop Login");
                getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            }
        }

        etEmail      = findViewById(R.id.etEmail);
        etPassword   = findViewById(R.id.etPassword);
        etBusinessName = findViewById(R.id.etBusinessName);
        etOwnerEmail = findViewById(R.id.etOwnerEmail);
        btnLogin     = findViewById(R.id.btnLogin);
        progressBar  = findViewById(R.id.progressBar);
        tvForgotPassword = findViewById(R.id.tvForgotPassword);

        apiService = ApiClient.getRetrofitInstance().create(ApiService.class);

        btnLogin.setOnClickListener(v -> attemptLogin());

        if (tvForgotPassword != null) {
            tvForgotPassword.setOnClickListener(v ->
                    Toast.makeText(this, getString(R.string.forgot_password_coming_soon), Toast.LENGTH_SHORT).show());
        }
    }

    private void attemptLogin() {
        String businessName = etBusinessName != null ? etBusinessName.getText().toString().trim() : "";
        String ownerEmail = etOwnerEmail != null ? etOwnerEmail.getText().toString().trim().toLowerCase() : "";
        String email    = etEmail.getText().toString().trim().toLowerCase();
        String password = etPassword.getText().toString().trim();

        if (email.isEmpty()) {
            etEmail.setError(getString(R.string.error_required_field));
            return;
        }
        if (password.isEmpty()) {
            etPassword.setError(getString(R.string.error_required_field));
            return;
        }
        if (businessName.isEmpty()) {
            if (etBusinessName != null) etBusinessName.setError(getString(R.string.error_business_name_required));
            return;
        }
        if (ownerEmail.isEmpty()) {
            if (etOwnerEmail != null) etOwnerEmail.setError(getString(R.string.error_required_field));
            return;
        }

        setLoading(true);

        // Prefer backend validation so accounts persist across restarts.
        SubshopAccountLoginRequest req = new SubshopAccountLoginRequest();
        req.setBusinessId(null);
        req.setBusinessName(businessName);
        req.setOwnerEmail(ownerEmail);
        req.setEmail(email);
        req.setPassword(password);

        apiService.loginSubshopAccount(req).enqueue(new Callback<SubshopAccountLoginResponse>() {
            @Override
            public void onResponse(Call<SubshopAccountLoginResponse> call, Response<SubshopAccountLoginResponse> response) {
                setLoading(false);
                if (response.isSuccessful() && response.body() != null) {
                    SubshopAccountLoginResponse body = response.body();

                    if (body.getEmployeeId() == null) {
                        loginWithStoredData(email, password);
                        return;
                    }

                    if ("Inactive".equalsIgnoreCase(body.getEmployeeStatus())) {
                        Toast.makeText(SubshopLoginActivity.this,
                                "This account has been deactivated. Contact your manager.",
                                Toast.LENGTH_LONG).show();
                        return;
                    }

                    // Save session + cache for offline fallback.
                    prefsManager.setSubshopMode(true);
                    prefsManager.setSubshopEmployeeId(body.getEmployeeId());
                    prefsManager.setSubshopEmployeeName(body.getEmployeeName());
                    prefsManager.setSubshopEmployeeEmail(body.getEmployeeEmail());
                    prefsManager.setSubshopPassword(email, password);
                    if (body.getBusinessId() != null && body.getBusinessId() > 0) {
                        businessId = body.getBusinessId();
                    } else if (businessId == null || businessId <= 0) {
                        businessId = prefsManager.getBusinessId();
                    }
                    if (businessId == null || businessId <= 0) businessId = -1L;
                    prefsManager.setBusinessId(businessId);

                    Employee emp = new Employee();
                    emp.setId(body.getEmployeeId());
                    emp.setFullName(body.getEmployeeName());
                    emp.setEmail(body.getEmployeeEmail());
                    // App model stores status as plain string.
                    emp.setStatus(body.getEmployeeStatus());

                    navigateToDashboard(emp);
                    return;
                }
                String errorMessage = "Login failed";
                try {
                    if (response.errorBody() != null) {
                        String raw = response.errorBody().string();
                        JSONObject obj = new JSONObject(raw);
                        if (obj.has("error")) {
                            errorMessage = obj.optString("error", errorMessage);
                        }
                    }
                } catch (Exception ignored) {
                }
                Toast.makeText(SubshopLoginActivity.this, errorMessage, Toast.LENGTH_LONG).show();
            }

            @Override
            public void onFailure(Call<SubshopAccountLoginResponse> call, Throwable t) {
                setLoading(false);
                // Network offline — allow login with stored credentials
                loginWithStoredData(email, password);
            }
        });
    }

    /**
     * Login using only data stored locally when server is unreachable.
     */
    private void loginWithStoredData(String email, String password) {
        long storedEmployeeId   = prefsManager.getSubshopEmployeeId();
        String storedName       = prefsManager.getSubshopEmployeeName();
        String storedEmail      = prefsManager.getSubshopEmployeeEmail();
        String storedPassword   = prefsManager.getSubshopPassword(email);

        if (storedPassword == null || storedPassword.isEmpty()) {
            Toast.makeText(this,
                    "No subshop account found for this email. Please register first.",
                    Toast.LENGTH_LONG).show();
            return;
        }

        if (!storedPassword.equals(password)) {
            etPassword.setError("Incorrect password");
            return;
        }

        // If this email matches the last saved subshop employee, use that
        if (email.equalsIgnoreCase(storedEmail) && storedEmployeeId != -1L) {
            prefsManager.setSubshopMode(true);

            Employee emp = new Employee();
            emp.setId(storedEmployeeId);
            emp.setFullName(storedName);
            emp.setEmail(storedEmail);

            // Best-effort sync: if the account was created earlier as "local-only",
            // register it on the backend now so the next restart still works.
            if (businessId != null && businessId != -1L) {
                SubshopAccountRegisterRequest req = new SubshopAccountRegisterRequest();
                req.setBusinessId(businessId);
                req.setEmployeeId(storedEmployeeId);
                req.setEmail(storedEmail);
                req.setPassword(password);

                apiService.registerSubshopAccount(req).enqueue(new Callback<Map<String, Object>>() {
                    @Override
                    public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                        // ignore (already registered or backend unreachable)
                    }

                    @Override
                    public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                        // ignore
                    }
                });
            }

            navigateToDashboard(emp);
        } else {
            // No cached data for this employee — cannot log in offline
            Toast.makeText(this,
                    "Cannot verify account. Connect to the internet and try again.",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void navigateToDashboard(Employee employee) {
        Intent intent = new Intent(this, SubshopDashboardActivity.class);
        intent.putExtra("employee_id",   employee.getId());
        intent.putExtra("employee_name", employee.getFullName());
        intent.putExtra("employee_email", employee.getEmail());
        intent.putExtra("business_id",   businessId);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(intent);
        finish();
    }

    private void setLoading(boolean loading) {
        if (progressBar != null) progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnLogin.setEnabled(!loading);
    }

    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return true;
    }
}
