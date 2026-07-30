package com.example.sbms;

import android.app.Dialog;
import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.sbms.adapter.ExpenseAdapter;
import com.example.sbms.api.ApiClient;
import com.example.sbms.api.ApiService;
import com.example.sbms.model.Expense;
import com.example.sbms.utils.LanguageHelper;
import com.example.sbms.utils.PreferencesManager;
import com.example.sbms.utils.ThemeHelper;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ExpensesActivity extends AppCompatActivity {

    private RecyclerView recyclerViewExpenses;
    private ExpenseAdapter expenseAdapter;
    private TextView tvTotalExpenses, tvNoExpenses;
    private FloatingActionButton fabAddExpense;
    private Button btnAutoGenerateSalaries;
    private PreferencesManager prefsManager;
    private ApiService apiService;
    private Long businessId;

    private static final String[] EXPENSE_CATEGORIES = {
            "Salary", "Renovation", "Utilities", "Rent", "Other"
    };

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
        setContentView(R.layout.activity_expenses);

        // Initialize
        initializeViews();
        setupRecyclerView();

        businessId = prefsManager.getBusinessId();
        apiService = ApiClient.getRetrofitInstance().create(ApiService.class);

        // Load data
        loadExpenses();
        loadTotalExpenses();

        // Set up buttons
        fabAddExpense.setOnClickListener(v -> showAddExpenseDialog());
        btnAutoGenerateSalaries.setOnClickListener(v -> autoGenerateSalaries());
    }

    private void initializeViews() {
        recyclerViewExpenses = findViewById(R.id.recyclerViewExpenses);
        tvTotalExpenses = findViewById(R.id.tvTotalExpenses);
        tvNoExpenses = findViewById(R.id.tvNoExpenses);
        fabAddExpense = findViewById(R.id.fabAddExpense);
        btnAutoGenerateSalaries = findViewById(R.id.btnAutoGenerateSalaries);
        androidx.appcompat.widget.Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(R.string.expenses);
        }
    }

    private void setupRecyclerView() {
        expenseAdapter = new ExpenseAdapter(this, new ArrayList<>(), this::deleteExpense);
        recyclerViewExpenses.setLayoutManager(new LinearLayoutManager(this));
        recyclerViewExpenses.setAdapter(expenseAdapter);
    }

    private void loadExpenses() {
        apiService.getAllExpenses(businessId).enqueue(new Callback<List<Expense>>() {
            @Override
            public void onResponse(Call<List<Expense>> call, Response<List<Expense>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    List<Expense> expenses = response.body();
                    if (expenses.isEmpty()) {
                        tvNoExpenses.setVisibility(View.VISIBLE);
                        recyclerViewExpenses.setVisibility(View.GONE);
                    } else {
                        tvNoExpenses.setVisibility(View.GONE);
                        recyclerViewExpenses.setVisibility(View.VISIBLE);
                        expenseAdapter.updateData(expenses);
                    }
                } else {
                    Toast.makeText(ExpensesActivity.this,
                            getString(R.string.error_loading_expenses),
                            Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<List<Expense>> call, Throwable t) {
                Toast.makeText(ExpensesActivity.this,
                        getString(R.string.error_network) + ": " + t.getMessage(),
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void loadTotalExpenses() {
        apiService.getTotalExpenses(businessId).enqueue(new Callback<Map<String, Double>>() {
            @Override
            public void onResponse(Call<Map<String, Double>> call, Response<Map<String, Double>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    Double total = response.body().get("totalExpenses");
                    if (total != null) {
                        tvTotalExpenses.setText(String.format("KES %.2f", total));
                    }
                }
            }

            @Override
            public void onFailure(Call<Map<String, Double>> call, Throwable t) {
                // Handle silently
            }
        });
    }

    private void showAddExpenseDialog() {
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_add_expense);
        dialog.setCancelable(true);

        Spinner spinnerCategory = dialog.findViewById(R.id.spinnerCategory);
        EditText etDescription = dialog.findViewById(R.id.etDescription);
        EditText etAmount = dialog.findViewById(R.id.etAmount);
        Button btnSave = dialog.findViewById(R.id.btnSave);
        Button btnCancel = dialog.findViewById(R.id.btnCancel);

        // Setup spinner
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, EXPENSE_CATEGORIES);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerCategory.setAdapter(adapter);

        btnCancel.setOnClickListener(v -> dialog.dismiss());

        btnSave.setOnClickListener(v -> {
            String category = spinnerCategory.getSelectedItem().toString();
            String description = etDescription.getText().toString().trim();
            String amountStr = etAmount.getText().toString().trim();

            if (description.isEmpty()) {
                etDescription.setError(getString(R.string.error_description_required));
                return;
            }

            if (amountStr.isEmpty()) {
                etAmount.setError(getString(R.string.error_amount_required));
                return;
            }

            double amount;
            try {
                amount = Double.parseDouble(amountStr);
                if (amount <= 0) {
                    etAmount.setError(getString(R.string.error_amount_positive));
                    return;
                }
            } catch (NumberFormatException e) {
                etAmount.setError(getString(R.string.error_invalid_amount));
                return;
            }

            // Create expense
            Expense expense = new Expense(category, description, amount);
            createExpense(expense);
            dialog.dismiss();
        });

        dialog.show();
        if (dialog.getWindow() != null) {
            android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
            int width = (int) (dm.widthPixels * 0.94f);
            dialog.getWindow().setLayout(width, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    private void createExpense(Expense expense) {
        apiService.createExpense(businessId, expense).enqueue(new Callback<Expense>() {
            @Override
            public void onResponse(Call<Expense> call, Response<Expense> response) {
                if (response.isSuccessful()) {
                    Toast.makeText(ExpensesActivity.this,
                            getString(R.string.expense_added_successfully),
                            Toast.LENGTH_SHORT).show();
                    loadExpenses();
                    loadTotalExpenses();
                } else {
                    Toast.makeText(ExpensesActivity.this,
                            getString(R.string.error_adding_expense),
                            Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<Expense> call, Throwable t) {
                Toast.makeText(ExpensesActivity.this,
                        getString(R.string.error_network) + ": " + t.getMessage(),
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void autoGenerateSalaries() {
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(R.string.auto_generate_salaries)
                .setMessage(R.string.confirm_auto_generate_salaries)
                .setPositiveButton(R.string.generate, (dialog, which) -> {
                    apiService.createSalaryExpenses(businessId).enqueue(new Callback<List<Expense>>() {
                        @Override
                        public void onResponse(Call<List<Expense>> call, Response<List<Expense>> response) {
                            if (response.isSuccessful() && response.body() != null) {
                                int count = response.body().size();
                                Toast.makeText(ExpensesActivity.this,
                                        count + " " + getString(R.string.salary_expenses_created),
                                        Toast.LENGTH_SHORT).show();
                                loadExpenses();
                                loadTotalExpenses();
                            } else {
                                Toast.makeText(ExpensesActivity.this,
                                        getString(R.string.error_generating_salaries),
                                        Toast.LENGTH_SHORT).show();
                            }
                        }

                        @Override
                        public void onFailure(Call<List<Expense>> call, Throwable t) {
                            Toast.makeText(ExpensesActivity.this,
                                    getString(R.string.error_network) + ": " + t.getMessage(),
                                    Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void deleteExpense(Expense expense) {
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(R.string.confirm_delete)
                .setMessage(R.string.confirm_delete_expense)
                .setPositiveButton(R.string.delete, (dialog, which) -> {
                    apiService.deleteExpense(expense.getId()).enqueue(new Callback<Void>() {
                        @Override
                        public void onResponse(Call<Void> call, Response<Void> response) {
                            if (response.isSuccessful()) {
                                Toast.makeText(ExpensesActivity.this,
                                        getString(R.string.expense_deleted),
                                        Toast.LENGTH_SHORT).show();
                                loadExpenses();
                                loadTotalExpenses();
                            }
                        }

                        @Override
                        public void onFailure(Call<Void> call, Throwable t) {
                            Toast.makeText(ExpensesActivity.this,
                                    getString(R.string.error_deleting_expense),
                                    Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return true;
    }
}