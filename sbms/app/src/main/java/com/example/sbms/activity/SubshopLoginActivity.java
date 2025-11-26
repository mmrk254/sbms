package com.example.sbms.activity;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.MenuItem;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.example.sbms.R;
import com.example.sbms.api.ApiClient;
import com.example.sbms.api.ApiService;
import com.example.sbms.model.Employee;
import com.example.sbms.utils.LanguageHelper;
import com.example.sbms.utils.PreferencesManager;
import com.example.sbms.utils.ThemeHelper;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class SubshopLoginActivity extends AppCompatActivity {

    private Toolbar toolbar;
    private TextInputEditText etEmail, etPassword;
    private MaterialButton btnLogin, btnCreateSubshop;

    private PreferencesManager prefsManager;
    private ApiService apiService;
    private long businessId = -1L;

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
        setContentView(R.layout.activity_subshop_login);

        apiService = ApiClient.getRetrofitInstance().create(ApiService.class);
        businessId = getIntent().getLongExtra("business_id", prefsManager.getBusinessId());

        initViews();
        setupToolbar();
        setupButtons();
    }

    private void initViews() {
        toolbar = findViewById(R.id.toolbar);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        btnLogin = findViewById(R.id.btnLogin);
        btnCreateSubshop = findViewById(R.id.btnCreateSubshop);
    }

    private void setupToolbar() {
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Subshop Login");
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
    }

    private void setupButtons() {
        btnLogin.setOnClickListener(v -> login());
        btnCreateSubshop.setOnClickListener(v -> {
            Intent intent = new Intent(this, SubshopRegisterActivity.class);
            intent.putExtra("business_id", businessId);
            startActivity(intent);
        });
    }

    private void login() {
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString().trim();

        if (email.isEmpty()) {
            etEmail.setError("Email is required");
            etEmail.requestFocus();
            return;
        }

        if (password.isEmpty()) {
            etPassword.setError("Password is required");
            etPassword.requestFocus();
            return;
        }

        // Validate employee credentials
        apiService.getAllEmployees(businessId).enqueue(new Callback<List<Employee>>() {
            @Override
            public void onResponse(Call<List<Employee>> call, Response<List<Employee>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    boolean found = false;
                    Employee matchedEmployee = null;

                    for (Employee emp : response.body()) {
                        if (email.equals(emp.getEmail())) {
                            found = true;
                            matchedEmployee = emp;
                            break;
                        }
                    }

                    if (found && matchedEmployee != null) {
                        // Check password
                        String savedPassword = prefsManager.getSubshopPassword(email);
                        if (savedPassword.isEmpty()) {
                            Toast.makeText(SubshopLoginActivity.this,
                                    "No subshop account found. Please create one first.",
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }

                        if (!password.equals(savedPassword)) {
                            Toast.makeText(SubshopLoginActivity.this,
                                    "Invalid password",
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }

                        // Save subshop session
                        prefsManager.setSubshopMode(true);
                        prefsManager.setSubshopEmployeeId(matchedEmployee.getId());
                        prefsManager.setSubshopEmployeeName(matchedEmployee.getFullName());
                        prefsManager.setSubshopEmployeeEmail(matchedEmployee.getEmail());

                        // Navigate to Subshop Dashboard
                        Intent intent = new Intent(SubshopLoginActivity.this, SubshopDashboardActivity.class);
                        intent.putExtra("business_id", businessId);
                        intent.putExtra("employee_id", matchedEmployee.getId());
                        intent.putExtra("employee_name", matchedEmployee.getFullName());
                        intent.putExtra("employee_email", matchedEmployee.getEmail());
                        startActivity(intent);
                        finish();
                    } else {
                        Toast.makeText(SubshopLoginActivity.this,
                                "Employee not found",
                                Toast.LENGTH_SHORT).show();
                    }
                }
            }

            @Override
            public void onFailure(Call<List<Employee>> call, Throwable t) {
                Toast.makeText(SubshopLoginActivity.this,
                        "Login failed: " + t.getMessage(),
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            onBackPressed();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}