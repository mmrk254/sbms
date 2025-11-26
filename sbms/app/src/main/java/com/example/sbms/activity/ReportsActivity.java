package com.example.sbms.activity;

import android.content.Context;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.example.sbms.R;
import com.example.sbms.api.ApiClient;
import com.example.sbms.api.ApiService;
import com.example.sbms.model.SaleRecord;
import com.example.sbms.model.Employee;
import com.example.sbms.model.Expense;
import com.example.sbms.model.Product;
import com.example.sbms.utils.LanguageHelper;
import com.example.sbms.utils.PreferencesManager;
import com.example.sbms.utils.ThemeHelper;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ReportsActivity extends AppCompatActivity {

    private Toolbar toolbar;
    private ChipGroup chipReportType, chipTimeRange;
    private LinearLayout layoutSalesReport, layoutInventoryReport, layoutFinancialReport,
            layoutEmployeeReport, layoutComparativeReport;
    private MaterialButton btnExportPdf, btnExportExcel, btnShare;

    // Sales Report Views
    private TextView tvSalesCount, tvSalesRevenue, tvAverageSale;

    // Inventory Report Views
    private TextView tvTotalProducts, tvLowStockProducts, tvTopProduct;

    // Financial Report Views
    private TextView tvTotalRevenue, tvTotalExpenses, tvNetProfit, tvProfitMargin;

    // Employee Report Views
    private TextView tvTotalEmployees, tvActiveEmployees, tvInactiveEmployees;

    // Summary Views
    private TextView tvReportTitle, tvReportSubtitle;

    private PreferencesManager prefsManager;
    private ApiService apiService;
    private long businessId = -1L;
    private String selectedTimeRange = "month";
    private String selectedReportType = "sales";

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
        setContentView(R.layout.activity_reports);

        apiService = ApiClient.getRetrofitInstance().create(ApiService.class);
        businessId = getIntent().getLongExtra("business_id", prefsManager.getBusinessId());

        initViews();
        setupToolbar();
        setupChips();
        setupButtons();
        setupBackPressedHandler();

        loadReport();
    }

    private void initViews() {
        toolbar = findViewById(R.id.toolbar);
        chipReportType = findViewById(R.id.chipReportType);
        chipTimeRange = findViewById(R.id.chipTimeRange);

        layoutSalesReport = findViewById(R.id.layoutSalesReport);
        layoutInventoryReport = findViewById(R.id.layoutInventoryReport);
        layoutFinancialReport = findViewById(R.id.layoutFinancialReport);
        layoutEmployeeReport = findViewById(R.id.layoutEmployeeReport);
        layoutComparativeReport = findViewById(R.id.layoutComparativeReport);

        btnExportPdf = findViewById(R.id.btnExportPdf);
        btnExportExcel = findViewById(R.id.btnExportExcel);
        btnShare = findViewById(R.id.btnShare);

        tvReportTitle = findViewById(R.id.tvReportTitle);
        tvReportSubtitle = findViewById(R.id.tvReportSubtitle);

        // Sales Report TextViews
        tvSalesCount = findViewById(R.id.tvSalesCount);
        tvSalesRevenue = findViewById(R.id.tvSalesRevenue);
        tvAverageSale = findViewById(R.id.tvAverageSale);

        // Inventory Report TextViews
        tvTotalProducts = findViewById(R.id.tvTotalProducts);
        tvLowStockProducts = findViewById(R.id.tvLowStockProducts);
        tvTopProduct = findViewById(R.id.tvTopProduct);

        // Financial Report TextViews
        tvTotalRevenue = findViewById(R.id.tvTotalRevenue);
        tvTotalExpenses = findViewById(R.id.tvTotalExpenses);
        tvNetProfit = findViewById(R.id.tvNetProfit);
        tvProfitMargin = findViewById(R.id.tvProfitMargin);

        // Employee Report TextViews
        tvTotalEmployees = findViewById(R.id.tvTotalEmployees);
        tvActiveEmployees = findViewById(R.id.tvActiveEmployees);
        tvInactiveEmployees = findViewById(R.id.tvInactiveEmployees);
    }

    private void setupToolbar() {
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Business Reports");
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
    }

    private void setupChips() {
        chipReportType.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.chipSalesReport) selectedReportType = "sales";
            else if (checkedId == R.id.chipInventoryReport) selectedReportType = "inventory";
            else if (checkedId == R.id.chipFinancialReport) selectedReportType = "financial";
            else if (checkedId == R.id.chipEmployeeReport) selectedReportType = "employee";
            else if (checkedId == R.id.chipComparativeReport) selectedReportType = "comparative";
            loadReport();
        });

        chipTimeRange.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.chipWeek) selectedTimeRange = "week";
            else if (checkedId == R.id.chipMonth) selectedTimeRange = "month";
            else if (checkedId == R.id.chipQuarter) selectedTimeRange = "quarter";
            else if (checkedId == R.id.chipYear) selectedTimeRange = "year";
            loadReport();
        });
    }

    private void setupButtons() {
        btnExportPdf.setOnClickListener(v -> Toast.makeText(this, "Exporting to PDF...", Toast.LENGTH_SHORT).show());
        btnExportExcel.setOnClickListener(v -> Toast.makeText(this, "Exporting to Excel...", Toast.LENGTH_SHORT).show());
        btnShare.setOnClickListener(v -> Toast.makeText(this, "Sharing report...", Toast.LENGTH_SHORT).show());
    }

    private void setupBackPressedHandler() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                finish();
            }
        });
    }

    private void loadReport() {
        hideAllReportLayouts();

        switch (selectedReportType) {
            case "sales": showSalesReport(); break;
            case "inventory": showInventoryReport(); break;
            case "financial": showFinancialReport(); break;
            case "employee": showEmployeeReport(); break;
            case "comparative": showComparativeReport(); break;
        }
    }

    private void hideAllReportLayouts() {
        layoutSalesReport.setVisibility(View.GONE);
        layoutInventoryReport.setVisibility(View.GONE);
        layoutFinancialReport.setVisibility(View.GONE);
        layoutEmployeeReport.setVisibility(View.GONE);
        layoutComparativeReport.setVisibility(View.GONE);
    }

    private void showSalesReport() {
        layoutSalesReport.setVisibility(View.VISIBLE);
        tvReportTitle.setText("Sales Performance Report");
        tvReportSubtitle.setText(getTimeRangeText());
        loadSalesData();
    }

    private void showInventoryReport() {
        layoutInventoryReport.setVisibility(View.VISIBLE);
        tvReportTitle.setText("Inventory Report");
        tvReportSubtitle.setText("Current Stock Levels");
        loadInventoryData();
    }

    private void showFinancialReport() {
        layoutFinancialReport.setVisibility(View.VISIBLE);
        tvReportTitle.setText("Financial Report");
        tvReportSubtitle.setText(getTimeRangeText());
        loadFinancialData();
    }

    private void showEmployeeReport() {
        layoutEmployeeReport.setVisibility(View.VISIBLE);
        tvReportTitle.setText("Employee Report");
        tvReportSubtitle.setText("Current Status");
        loadEmployeeData();
    }

    private void showComparativeReport() {
        layoutComparativeReport.setVisibility(View.VISIBLE);
        tvReportTitle.setText("Comparative Analysis");
        tvReportSubtitle.setText("Period-over-Period Comparison");
    }

    private String getTimeRangeText() {
        switch (selectedTimeRange) {
            case "week": return "Last 7 Days";
            case "month": return "Last 30 Days";
            case "quarter": return "Last 3 Months";
            case "year": return "Last 12 Months";
            default: return "Current Period";
        }
    }

    private void loadSalesData() {
        apiService.getSalesForBusiness(businessId).enqueue(new Callback<List<SaleRecord>>() {
            @Override
            public void onResponse(Call<List<SaleRecord>> call, Response<List<SaleRecord>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    List<SaleRecord> allSales = response.body();
                    List<SaleRecord> filteredSales = filterByTimeRange(allSales);

                    double totalRevenue = 0;
                    for (SaleRecord sale : filteredSales) {
                        totalRevenue += sale.getAmountPaidKes() != null ? sale.getAmountPaidKes() : 0;
                    }

                    int salesCount = filteredSales.size();
                    double averageSale = salesCount > 0 ? totalRevenue / salesCount : 0;

                    tvSalesCount.setText(String.valueOf(salesCount));
                    tvSalesRevenue.setText(String.format("KES %.2f", totalRevenue));
                    tvAverageSale.setText(String.format("KES %.2f", averageSale));
                }
            }

            @Override
            public void onFailure(Call<List<SaleRecord>> call, Throwable t) {
                Toast.makeText(ReportsActivity.this, "Failed to load sales data", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void loadInventoryData() {
        apiService.getAllProducts(businessId).enqueue(new Callback<List<Product>>() {
            @Override
            public void onResponse(Call<List<Product>> call, Response<List<Product>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    List<Product> products = response.body();
                    int totalProducts = products.size();
                    int lowStockCount = 0;
                    String topProduct = "N/A";
                    int maxStock = 0;

                    for (Product product : products) {
                        Integer stock = product.getStock();
                        Integer lowStockPoint = product.getLowStockPoint();

                        if (stock != null && lowStockPoint != null && stock <= lowStockPoint) {
                            lowStockCount++;
                        }
                        if (stock != null && stock > maxStock) {
                            maxStock = stock;
                            topProduct = product.getName();
                        }
                    }

                    tvTotalProducts.setText(String.valueOf(totalProducts));
                    tvLowStockProducts.setText(String.valueOf(lowStockCount));
                    tvTopProduct.setText(topProduct + " (" + maxStock + " units)");
                }
            }

            @Override
            public void onFailure(Call<List<Product>> call, Throwable t) {
                Toast.makeText(ReportsActivity.this, "Failed to load inventory data", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void loadFinancialData() {
        // Load revenue from sales
        apiService.getSalesForBusiness(businessId).enqueue(new Callback<List<SaleRecord>>() {
            @Override
            public void onResponse(Call<List<SaleRecord>> call, Response<List<SaleRecord>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    List<SaleRecord> filteredSales = filterByTimeRange(response.body());

                    double totalRevenue = 0;
                    for (SaleRecord sale : filteredSales) {
                        totalRevenue += sale.getAmountPaidKes() != null ? sale.getAmountPaidKes() : 0;
                    }

                    tvTotalRevenue.setText(String.format("KES %.2f", totalRevenue));

                    // Now load expenses
                    loadExpensesData(totalRevenue);
                }
            }

            @Override
            public void onFailure(Call<List<SaleRecord>> call, Throwable t) {
                Toast.makeText(ReportsActivity.this, "Failed to load financial data", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void loadExpensesData(double totalRevenue) {
        apiService.getAllExpenses(businessId).enqueue(new Callback<List<Expense>>() {
            @Override
            public void onResponse(Call<List<Expense>> call, Response<List<Expense>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    double totalExpenses = 0;
                    for (Expense expense : response.body()) {
                        totalExpenses += expense.getAmount() != null ? expense.getAmount() : 0;
                    }

                    double netProfit = totalRevenue - totalExpenses;
                    double profitMargin = totalRevenue > 0 ? (netProfit / totalRevenue) * 100 : 0;

                    tvTotalExpenses.setText(String.format("KES %.2f", totalExpenses));
                    tvNetProfit.setText(String.format("KES %.2f", netProfit));
                    tvProfitMargin.setText(String.format("%.2f%%", profitMargin));
                }
            }

            @Override
            public void onFailure(Call<List<Expense>> call, Throwable t) {
                Toast.makeText(ReportsActivity.this, "Failed to load expenses data", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void loadEmployeeData() {
        apiService.getAllEmployees(businessId).enqueue(new Callback<List<Employee>>() {
            @Override
            public void onResponse(Call<List<Employee>> call, Response<List<Employee>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    List<Employee> employees = response.body();
                    int totalEmployees = employees.size();
                    int activeCount = 0;
                    int inactiveCount = 0;

                    for (Employee emp : employees) {
                        if ("Active".equals(emp.getStatus())) {
                            activeCount++;
                        } else {
                            inactiveCount++;
                        }
                    }

                    tvTotalEmployees.setText(String.valueOf(totalEmployees));
                    tvActiveEmployees.setText(String.valueOf(activeCount));
                    tvInactiveEmployees.setText(String.valueOf(inactiveCount));
                }
            }

            @Override
            public void onFailure(Call<List<Employee>> call, Throwable t) {
                Toast.makeText(ReportsActivity.this, "Failed to load employee data", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private List<SaleRecord> filterByTimeRange(List<SaleRecord> allSales) {
        List<SaleRecord> filtered = new ArrayList<>();
        long currentTime = System.currentTimeMillis();
        long rangeMillis = getTimeRangeInMillis();
        long startTime = currentTime - rangeMillis;

        for (SaleRecord sale : allSales) {
            Long timestamp = sale.getTimestampMillis();
            if (timestamp != null && timestamp >= startTime && timestamp <= currentTime) {
                filtered.add(sale);
            }
        }

        return filtered;
    }

    private long getTimeRangeInMillis() {
        switch (selectedTimeRange) {
            case "week":
                return 7L * 24 * 60 * 60 * 1000; // 7 days
            case "month":
                return 30L * 24 * 60 * 60 * 1000; // 30 days
            case "quarter":
                return 90L * 24 * 60 * 60 * 1000; // 90 days
            case "year":
                return 365L * 24 * 60 * 60 * 1000; // 365 days
            default:
                return 30L * 24 * 60 * 60 * 1000; // Default to 30 days
        }
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            getOnBackPressedDispatcher().onBackPressed();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}