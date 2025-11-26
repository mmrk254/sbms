package com.example.sbms.activity;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import com.example.sbms.R;
import com.example.sbms.adapter.EmployeeAdapter;
import com.example.sbms.api.ApiClient;
import com.example.sbms.api.ApiService;
import com.example.sbms.model.Employee;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import java.util.*;

public class EmployeesActivity extends AppCompatActivity implements EmployeeAdapter.OnEmployeeClickListener {

    private RecyclerView rvEmployees;
    private EmployeeAdapter adapter;
    private SwipeRefreshLayout swipeRefresh;
    private EditText etSearch;
    private Spinner spinnerFilter;
    private TextView tvTotalEmployees, tvActiveEmployees;
    private LinearLayout emptyState;
    private FloatingActionButton fabAddEmployee;

    private long businessId = -1L;
    private List<Employee> allEmployees = new ArrayList<>();
    private ApiService apiService;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_employees);

        // Get business ID
        businessId = getIntent().getLongExtra("business_id", -1L);
        if (businessId == -1L) {
            SharedPreferences prefs = getSharedPreferences("user_prefs", MODE_PRIVATE);
            businessId = prefs.getLong("business_id", -1L);
        }

        apiService = ApiClient.getRetrofitInstance().create(ApiService.class);

        initViews();
        setupToolbar();
        setupRecyclerView();
        setupListeners();
        loadEmployees();
    }

    private void initViews() {
        Toolbar toolbar = findViewById(R.id.toolbar);
        rvEmployees = findViewById(R.id.rvEmployees);
        swipeRefresh = findViewById(R.id.swipeRefresh);
        etSearch = findViewById(R.id.etSearch);
        spinnerFilter = findViewById(R.id.spinnerFilter);
        tvTotalEmployees = findViewById(R.id.tvTotalEmployees);
        tvActiveEmployees = findViewById(R.id.tvActiveEmployees);
        emptyState = findViewById(R.id.emptyState);
        fabAddEmployee = findViewById(R.id.fabAddEmployee);

        setSupportActionBar(toolbar);
    }

    private void setupToolbar() {
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Employees");
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
    }

    private void setupRecyclerView() {
        adapter = new EmployeeAdapter(this);
        rvEmployees.setLayoutManager(new LinearLayoutManager(this));
        rvEmployees.setAdapter(adapter);
    }

    private void setupListeners() {
        // Filter spinner
        ArrayAdapter<String> filterAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item,
                new String[]{"All", "Active", "Inactive"});
        filterAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerFilter.setAdapter(filterAdapter);
        spinnerFilter.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                filterEmployees();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });

        // Search
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterEmployees();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        // Swipe refresh
        swipeRefresh.setOnRefreshListener(this::loadEmployees);

        // FAB
        fabAddEmployee.setOnClickListener(v -> showAddEditDialog(null));
    }

    private void loadEmployees() {
        swipeRefresh.setRefreshing(true);

        apiService.getAllEmployees(businessId).enqueue(new Callback<List<Employee>>() {
            @Override
            public void onResponse(Call<List<Employee>> call, Response<List<Employee>> response) {
                swipeRefresh.setRefreshing(false);
                if (response.isSuccessful() && response.body() != null) {
                    allEmployees = response.body();
                    filterEmployees();
                    updateStats();
                } else {
                    Toast.makeText(EmployeesActivity.this, "Failed to load employees", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<List<Employee>> call, Throwable t) {
                swipeRefresh.setRefreshing(false);
                Toast.makeText(EmployeesActivity.this, "Error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void filterEmployees() {
        String searchQuery = etSearch.getText().toString().toLowerCase().trim();
        String filterStatus = spinnerFilter.getSelectedItem().toString();

        List<Employee> filtered = new ArrayList<>();
        for (Employee emp : allEmployees) {
            // Apply status filter
            boolean statusMatch = filterStatus.equals("All") ||
                    (filterStatus.equals("Active") && "Active".equals(emp.getStatus())) ||
                    (filterStatus.equals("Inactive") && "Inactive".equals(emp.getStatus()));

            // Apply search filter
            boolean searchMatch = searchQuery.isEmpty() ||
                    emp.getFullName().toLowerCase().contains(searchQuery) ||
                    (emp.getPosition() != null && emp.getPosition().toLowerCase().contains(searchQuery));

            if (statusMatch && searchMatch) {
                filtered.add(emp);
            }
        }

        adapter.setEmployees(filtered);
        emptyState.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
        rvEmployees.setVisibility(filtered.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void updateStats() {
        tvTotalEmployees.setText(String.valueOf(allEmployees.size()));

        int activeCount = 0;
        for (Employee emp : allEmployees) {
            if ("Active".equals(emp.getStatus())) {
                activeCount++;
            }
        }
        tvActiveEmployees.setText(String.valueOf(activeCount));
    }

    private void showAddEditDialog(Employee employee) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_employee, null);

        TextView tvTitle = dialogView.findViewById(R.id.tvDialogTitle);
        TextInputEditText etFullName = dialogView.findViewById(R.id.etFullName);
        TextInputEditText etPosition = dialogView.findViewById(R.id.etPosition);
        TextInputEditText etEmail = dialogView.findViewById(R.id.etEmail);
        TextInputEditText etPhone = dialogView.findViewById(R.id.etPhone);
        TextInputEditText etSalary = dialogView.findViewById(R.id.etSalary);
        Spinner spinnerStatus = dialogView.findViewById(R.id.spinnerStatus);

        // Setup status spinner
        ArrayAdapter<String> statusAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item,
                new String[]{"Active", "Inactive"});
        statusAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerStatus.setAdapter(statusAdapter);

        // If editing, populate fields
        if (employee != null) {
            tvTitle.setText("Edit Employee");
            etFullName.setText(employee.getFullName());
            etPosition.setText(employee.getPosition());
            etEmail.setText(employee.getEmail());
            etPhone.setText(employee.getPhone());
            etSalary.setText(employee.getSalary());
            spinnerStatus.setSelection("Active".equals(employee.getStatus()) ? 0 : 1);
        }

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        dialogView.findViewById(R.id.btnCancel).setOnClickListener(v -> dialog.dismiss());

        dialogView.findViewById(R.id.btnSave).setOnClickListener(v -> {
            String fullName = etFullName.getText().toString().trim();
            String position = etPosition.getText().toString().trim();
            String email = etEmail.getText().toString().trim();
            String phone = etPhone.getText().toString().trim();
            String salary = etSalary.getText().toString().trim();
            String status = spinnerStatus.getSelectedItem().toString();

            if (fullName.isEmpty()) {
                Toast.makeText(this, "Full name is required", Toast.LENGTH_SHORT).show();
                return;
            }

            Map<String, Object> employeeData = new HashMap<>();
            employeeData.put("fullName", fullName);
            employeeData.put("position", position.isEmpty() ? null : position);
            employeeData.put("email", email.isEmpty() ? null : email);
            employeeData.put("phone", phone.isEmpty() ? null : phone);
            employeeData.put("salary", salary.isEmpty() ? "0" : salary);
            employeeData.put("status", status);

            if (employee == null) {
                createEmployee(employeeData, dialog);
            } else {
                updateEmployee(employee.getId(), employeeData, dialog);
            }
        });

        dialog.show();
    }

    private void createEmployee(Map<String, Object> employeeData, AlertDialog dialog) {
        apiService.createEmployee(businessId, employeeData).enqueue(new Callback<Employee>() {
            @Override
            public void onResponse(Call<Employee> call, Response<Employee> response) {
                if (response.isSuccessful()) {
                    Toast.makeText(EmployeesActivity.this, "Employee added successfully", Toast.LENGTH_SHORT).show();
                    dialog.dismiss();
                    loadEmployees();
                } else {
                    Toast.makeText(EmployeesActivity.this, "Failed to add employee", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<Employee> call, Throwable t) {
                Toast.makeText(EmployeesActivity.this, "Error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void updateEmployee(Long id, Map<String, Object> employeeData, AlertDialog dialog) {
        apiService.updateEmployee(id, businessId, employeeData).enqueue(new Callback<Employee>() {
            @Override
            public void onResponse(Call<Employee> call, Response<Employee> response) {
                if (response.isSuccessful()) {
                    Toast.makeText(EmployeesActivity.this, "Employee updated successfully", Toast.LENGTH_SHORT).show();
                    dialog.dismiss();
                    loadEmployees();
                } else {
                    Toast.makeText(EmployeesActivity.this, "Failed to update employee", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<Employee> call, Throwable t) {
                Toast.makeText(EmployeesActivity.this, "Error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onEmployeeClick(Employee employee) {
        // Show employee details
        showAddEditDialog(employee);
    }

    @Override
    public void onEmployeeEdit(Employee employee) {
        showAddEditDialog(employee);
    }

    @Override
    public void onEmployeeDelete(Employee employee) {
        new AlertDialog.Builder(this)
                .setTitle("Delete Employee")
                .setMessage("Are you sure you want to delete " + employee.getFullName() + "?")
                .setPositiveButton("Delete", (dialog, which) -> deleteEmployee(employee.getId()))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void deleteEmployee(Long id) {
        apiService.deleteEmployee(id, businessId).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                if (response.isSuccessful()) {
                    Toast.makeText(EmployeesActivity.this, "Employee deleted successfully", Toast.LENGTH_SHORT).show();
                    loadEmployees();
                } else {
                    Toast.makeText(EmployeesActivity.this, "Failed to delete employee", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                Toast.makeText(EmployeesActivity.this, "Error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}