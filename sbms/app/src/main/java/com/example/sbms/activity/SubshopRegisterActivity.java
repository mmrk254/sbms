package com.example.sbms.activity;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.MenuItem;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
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
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class SubshopRegisterActivity extends AppCompatActivity {

    private Toolbar toolbar;
    private TextInputLayout tilEmployee;
    private AutoCompleteTextView actvEmployee;
    private TextInputEditText etPassword, etConfirmPassword;
    private MaterialButton btnRegister;

    private PreferencesManager prefsManager;
    private ApiService apiService;
    private long businessId = -1L;
    private List<Employee> employees;
    private Employee selectedEmployee;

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
        setContentView(R.layout.activity_subshop_register);

        apiService = ApiClient.getRetrofitInstance().create(ApiService.class);
        businessId = getIntent().getLongExtra("business_id", prefsManager.getBusinessId());

        initViews();
        setupToolbar();
        loadEmployees();
        setupButtons();
    }

    private void initViews() {
        toolbar = findViewById(R.id.toolbar);
        tilEmployee = findViewById(R.id.tilEmployee);
        actvEmployee = findViewById(R.id.actvEmployee);
        etPassword = findViewById(R.id.etPassword);
        etConfirmPassword = findViewById(R.id.etConfirmPassword);
        btnRegister = findViewById(R.id.btnRegister);
    }

    private void setupToolbar() {
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Create Subshop Account");
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
    }

    private void loadEmployees() {
        apiService.getAllEmployees(businessId).enqueue(new Callback<List<Employee>>() {
            @Override
            public void onResponse(Call<List<Employee>> call, Response<List<Employee>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    employees = response.body();
                    setupEmployeeDropdown();
                }
            }

            @Override
            public void onFailure(Call<List<Employee>> call, Throwable t) {
                Toast.makeText(SubshopRegisterActivity.this, "Failed to load employees", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void setupEmployeeDropdown() {
        List<String> employeeNames = new ArrayList<>();
        for (Employee emp : employees) {
            employeeNames.add(emp.getFullName() + " (" + emp.getEmail() + ")");
        }

        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_dropdown_item_1line, employeeNames);
        actvEmployee.setAdapter(adapter);

        actvEmployee.setOnItemClickListener((parent, view, position, id) -> {
            selectedEmployee = employees.get(position);
        });
    }

    private void setupButtons() {
        btnRegister.setOnClickListener(v -> registerSubshop());
    }

    private void registerSubshop() {
        if (selectedEmployee == null) {
            Toast.makeText(this, "Please select an employee", Toast.LENGTH_SHORT).show();
            return;
        }

        String password = etPassword.getText().toString().trim();
        String confirmPassword = etConfirmPassword.getText().toString().trim();

        if (password.isEmpty()) {
            etPassword.setError("Password is required");
            etPassword.requestFocus();
            return;
        }

        if (password.length() < 6) {
            etPassword.setError("Password must be at least 6 characters");
            etPassword.requestFocus();
            return;
        }

        if (!password.equals(confirmPassword)) {
            etConfirmPassword.setError("Passwords do not match");
            etConfirmPassword.requestFocus();
            return;
        }

        // Save subshop credentials
        prefsManager.setSubshopPassword(selectedEmployee.getEmail(), password);

        Toast.makeText(this, "Subshop account created successfully!", Toast.LENGTH_SHORT).show();

        // Navigate back to login
        finish();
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