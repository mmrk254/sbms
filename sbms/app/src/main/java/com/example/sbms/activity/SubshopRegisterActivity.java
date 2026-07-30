package com.example.sbms.activity;

import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.example.sbms.R;
import com.example.sbms.api.ApiClient;
import com.example.sbms.api.ApiService;
import com.example.sbms.model.Employee;
import com.example.sbms.model.SubshopAccountRegisterRequest;
import com.example.sbms.utils.LanguageHelper;
import com.example.sbms.utils.PreferencesManager;
import com.example.sbms.utils.ThemeHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class SubshopRegisterActivity extends AppCompatActivity {

    private AutoCompleteTextView actvEmployee;
    private EditText etShopLocation, etPassword, etConfirmPassword;
    private Button btnRegister;
    private ProgressBar progressBar;

    private PreferencesManager prefsManager;
    private ApiService apiService;
    private Long businessId;
    private List<Employee> employeeList = new ArrayList<>();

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
        setContentView(R.layout.activity_subshop_register);

        businessId = getIntent().getLongExtra("business_id", -1L);
        if (businessId == -1L) {
            businessId = prefsManager.getBusinessId();
        }

        Toolbar toolbar = findViewById(R.id.toolbar);
        if (toolbar != null) {
            setSupportActionBar(toolbar);
            if (getSupportActionBar() != null) {
                getSupportActionBar().setTitle("Register Subshop Account");
                getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            }
        }

        actvEmployee       = findViewById(R.id.actvEmployee);
        etShopLocation     = findViewById(R.id.etShopLocation);
        etPassword         = findViewById(R.id.etPassword);
        etConfirmPassword  = findViewById(R.id.etConfirmPassword);
        btnRegister        = findViewById(R.id.btnRegister);
        progressBar        = findViewById(R.id.progressBar);

        apiService = ApiClient.getRetrofitInstance().create(ApiService.class);

        loadEmployees();

        btnRegister.setOnClickListener(v -> register());
    }

    private void loadEmployees() {
        if (businessId == -1L) {
            Toast.makeText(this, "Business ID not found", Toast.LENGTH_SHORT).show();
            return;
        }

        setLoading(true);
        apiService.getAllEmployees(businessId).enqueue(new Callback<List<Employee>>() {
            @Override
            public void onResponse(Call<List<Employee>> call, Response<List<Employee>> response) {
                setLoading(false);
                if (response.isSuccessful() && response.body() != null) {
                    employeeList = response.body();
                    List<String> names = new ArrayList<>();
                    for (Employee emp : employeeList) {
                        names.add(emp.getFullName() + " (" + emp.getEmail() + ")");
                    }
                    ArrayAdapter<String> adapter = new ArrayAdapter<>(
                            SubshopRegisterActivity.this,
                            android.R.layout.simple_dropdown_item_1line,
                            names);
                    actvEmployee.setAdapter(adapter);
                } else {
                    Toast.makeText(SubshopRegisterActivity.this,
                            "Failed to load employees", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<List<Employee>> call, Throwable t) {
                setLoading(false);
                Toast.makeText(SubshopRegisterActivity.this,
                        getString(R.string.error_network), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void register() {
        String selectedText = actvEmployee.getText().toString().trim();
        String shopLocation = etShopLocation.getText().toString().trim();
        String password     = etPassword.getText().toString().trim();
        String confirm      = etConfirmPassword.getText().toString().trim();

        if (selectedText.isEmpty()) {
            actvEmployee.setError("Please select an employee");
            return;
        }
        if (password.length() < 6) {
            etPassword.setError("Minimum 6 characters");
            return;
        }
        if (!password.equals(confirm)) {
            etConfirmPassword.setError("Passwords do not match");
            return;
        }
        if (shopLocation.isEmpty()) {
            etShopLocation.setError("Shop location is required");
            return;
        }

        // Find the employee matching the selection
        Employee selected = null;
        for (Employee emp : employeeList) {
            String label = emp.getFullName() + " (" + emp.getEmail() + ")";
            if (label.equals(selectedText)) {
                selected = emp;
                break;
            }
        }

        if (selected == null) {
            actvEmployee.setError("Select an employee from the list");
            return;
        }

        // Cache locally for offline fallback
        String email = selected.getEmail().toLowerCase();
        prefsManager.setSubshopPassword(email, password);
        prefsManager.setSubshopEmployeeId(selected.getId());
        prefsManager.setSubshopEmployeeName(selected.getFullName());
        prefsManager.setSubshopEmployeeEmail(email);
        prefsManager.setBusinessId(businessId);

        // Persist account on backend (so it survives reinstall / app clear)
        setLoading(true);
        final String employeeFullName = selected.getFullName();
        SubshopAccountRegisterRequest req = new SubshopAccountRegisterRequest();
        req.setBusinessId(businessId);
        req.setEmployeeId(selected.getId());
        req.setEmail(email);
        req.setPassword(password);
        req.setShopLocation(shopLocation);

        apiService.registerSubshopAccount(req).enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                setLoading(false);
                if (response.isSuccessful()) {
                    Toast.makeText(SubshopRegisterActivity.this,
                            "Subshop account saved for " + employeeFullName,
                            Toast.LENGTH_LONG).show();
                    finish();
                } else {
                    String error = "Subshop account created locally, but backend saving failed";
                    if (response.errorBody() != null) {
                        error += ". Please try again.";
                    }
                    Toast.makeText(SubshopRegisterActivity.this, error, Toast.LENGTH_LONG).show();
                    finish();
                }
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                setLoading(false);
                Toast.makeText(SubshopRegisterActivity.this,
                        "Saved locally. Connect to internet to sync account.",
                        Toast.LENGTH_LONG).show();
                finish();
            }
        });
    }

    private void setLoading(boolean loading) {
        if (progressBar != null) progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        if (btnRegister != null) btnRegister.setEnabled(!loading);
    }

    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return true;
    }
}
