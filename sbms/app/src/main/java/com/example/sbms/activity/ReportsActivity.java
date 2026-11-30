package com.example.sbms.activity;

import android.content.Context;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;
import android.app.DatePickerDialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.net.Uri;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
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
import com.github.mikephil.charting.charts.BarChart;
import com.github.mikephil.charting.charts.LineChart;
import com.github.mikephil.charting.charts.PieChart;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.data.Entry;
import com.github.mikephil.charting.data.LineData;
import com.github.mikephil.charting.data.LineDataSet;
import com.github.mikephil.charting.data.PieData;
import com.github.mikephil.charting.data.PieDataSet;
import com.github.mikephil.charting.data.PieEntry;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.github.mikephil.charting.utils.ColorTemplate;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStreamWriter;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ReportsActivity extends AppCompatActivity {
    private static final String RANGE_ALL_TIME = "all_time";
    private static final String RANGE_TODAY = "today";
    private static final String RANGE_TIMELINE = "timeline";

    private Toolbar toolbar;
    private ChipGroup chipReportType;
    private LinearLayout chipTimeRange;
    private androidx.core.widget.NestedScrollView reportsScroll;
    private com.google.android.material.card.MaterialCardView reportSideMenu;
    private FloatingActionButton btnHamburger;
    private MaterialButton btnReportSales, btnReportInventory, btnReportFinancial,
            btnReportEmployee, btnReportComparative, btnReportInvoices, btnReportSme;
    private MaterialButton btnRangeAllTime, btnRangeToday, btnRangeTimeline;
    private LinearLayout layoutSalesReport, layoutInventoryReport, layoutFinancialReport,
            layoutEmployeeReport, layoutComparativeReport, layoutInvoicesReport, layoutSmeReport;
    private MaterialButton btnExportPdf, btnExportExcel, btnShare;

    // Sales Report Views
    private TextView tvSalesCount, tvSalesRevenue, tvAverageSale;
    private LineChart salesLineChart;

    // Inventory Report Views
    private TextView tvTotalProducts, tvLowStockProducts, tvTopProduct;
    private BarChart inventoryBarChart;
    private PieChart categoryPieChart;

    // Financial Report Views
    private TextView tvTotalRevenue, tvTotalExpenses, tvNetProfit, tvProfitMargin;
    private BarChart revenueBarChart;
    private PieChart expensePieChart;

    // Employee Report Views
    private TextView tvTotalEmployees, tvActiveEmployees, tvInactiveEmployees;

    // Summary Views
    private TextView tvReportTitle, tvReportSubtitle;
    private TextView tvComparativeCurrentRevenue, tvComparativePreviousRevenue,
            tvComparativeGrowthRate, tvComparativeDelta;
    private TextView tvInvoiceSummary, tvInvoiceList, tvSmeHealth, tvSmeActions;

    private PreferencesManager prefsManager;
    private ApiService apiService;
    private long businessId = -1L;
    private long employeeId = -1L;
    private boolean subshopMode = false;
    private String selectedTimeRange = RANGE_ALL_TIME;
    private String selectedReportType = "sales";
    private long selectedTimelineStart = -1L;
    private long selectedTimelineEnd = -1L;

    // Store current data for export
    private List<SaleRecord> currentSalesData;
    private List<Product> currentInventoryData;
    private List<Employee> currentEmployeeData;
    private List<Expense> currentExpenseData;
    private double currentRevenue = 0;
    private double currentExpenses = 0;
    private double comparativeCurrentRevenue = 0;
    private double comparativePreviousRevenue = 0;
    private int currentInvoiceCount = 0;
    private double currentAverageInvoiceValue = 0;
    private float dX;
    private float dY;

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
        resolveSessionContext();

        if (businessId <= 0) {
            Toast.makeText(this, "Business session expired. Please log in again.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        initViews();
        configureReportExperience();
        setupToolbar();
        setupChips();
        setupButtons();
        setupBackPressedHandler();

        loadReport();
        loadBusinessLogoFromAccount();
    }

    private void resolveSessionContext() {
        businessId = getIntent().getLongExtra("business_id", -1L);
        if (businessId <= 0) {
            businessId = prefsManager.getBusinessId();
        }

        boolean intentSubshopMode = getIntent().getBooleanExtra("subshop_mode", false);
        subshopMode = intentSubshopMode || prefsManager.isSubshopMode();
        if (subshopMode) {
            employeeId = getIntent().getLongExtra("employee_id", prefsManager.getSubshopEmployeeId());
            if (employeeId <= 0) {
                subshopMode = false;
            }
        } else {
            employeeId = -1L;
        }
    }

    private void configureReportExperience() {
        if (subshopMode) {
            if (btnReportInventory != null) btnReportInventory.setVisibility(View.GONE);
            if (btnReportFinancial != null) btnReportFinancial.setVisibility(View.GONE);
            if (btnReportEmployee != null) btnReportEmployee.setVisibility(View.GONE);
            if (btnReportInvoices != null) btnReportInvoices.setText("Customers");
            if (btnReportComparative != null) btnReportComparative.setText("Trends");
            if (btnReportSme != null) btnReportSme.setText("Momentum");
            if ("inventory".equals(selectedReportType)
                    || "financial".equals(selectedReportType)
                    || "employee".equals(selectedReportType)) {
                selectedReportType = "sales";
            }
        } else {
            if (btnReportInvoices != null) btnReportInvoices.setText("Invoice Lab");
            if (btnReportSme != null) btnReportSme.setText("Growth Pulse");
        }
    }

    private void initViews() {
        toolbar = findViewById(R.id.toolbar);
        reportsScroll = findViewById(R.id.reportsScroll);
        reportSideMenu = findViewById(R.id.reportSideMenu);
        btnHamburger = findViewById(R.id.btnHamburger);
        chipReportType = findViewById(R.id.chipReportType);
        chipTimeRange = findViewById(R.id.chipTimeRange);
        btnReportSales = findViewById(R.id.btnReportSales);
        btnReportInventory = findViewById(R.id.btnReportInventory);
        btnReportFinancial = findViewById(R.id.btnReportFinancial);
        btnReportEmployee = findViewById(R.id.btnReportEmployee);
        btnReportComparative = findViewById(R.id.btnReportComparative);
        btnReportInvoices = findViewById(R.id.btnReportInvoices);
        btnReportSme = findViewById(R.id.btnReportSme);
        btnRangeAllTime = findViewById(R.id.btnRangeAllTime);
        btnRangeToday = findViewById(R.id.btnRangeToday);
        btnRangeTimeline = findViewById(R.id.btnRangeTimeline);

        layoutSalesReport = findViewById(R.id.layoutSalesReport);
        layoutInventoryReport = findViewById(R.id.layoutInventoryReport);
        layoutFinancialReport = findViewById(R.id.layoutFinancialReport);
        layoutEmployeeReport = findViewById(R.id.layoutEmployeeReport);
        layoutComparativeReport = findViewById(R.id.layoutComparativeReport);
        layoutInvoicesReport = findViewById(R.id.layoutInvoicesReport);
        layoutSmeReport = findViewById(R.id.layoutSmeReport);

        btnExportPdf = findViewById(R.id.btnExportPdf);
        btnExportExcel = findViewById(R.id.btnExportExcel);
        btnShare = findViewById(R.id.btnShare);

        tvReportTitle = findViewById(R.id.tvReportTitle);
        tvReportSubtitle = findViewById(R.id.tvReportSubtitle);

        // Sales Report TextViews and Charts
        tvSalesCount = findViewById(R.id.tvSalesCount);
        tvSalesRevenue = findViewById(R.id.tvSalesRevenue);
        tvAverageSale = findViewById(R.id.tvAverageSale);
        salesLineChart = findViewById(R.id.salesLineChart);

        // Inventory Report TextViews and Charts
        tvTotalProducts = findViewById(R.id.tvTotalProducts);
        tvLowStockProducts = findViewById(R.id.tvLowStockProducts);
        tvTopProduct = findViewById(R.id.tvTopProduct);
        inventoryBarChart = findViewById(R.id.inventoryBarChart);
        categoryPieChart = findViewById(R.id.categoryPieChart);

        // Financial Report TextViews and Charts
        tvTotalRevenue = findViewById(R.id.tvTotalRevenue);
        tvTotalExpenses = findViewById(R.id.tvTotalExpenses);
        tvNetProfit = findViewById(R.id.tvNetProfit);
        tvProfitMargin = findViewById(R.id.tvProfitMargin);
        revenueBarChart = findViewById(R.id.revenueBarChart);
        expensePieChart = findViewById(R.id.expensePieChart);

        // Employee Report TextViews
        tvTotalEmployees = findViewById(R.id.tvTotalEmployees);
        tvActiveEmployees = findViewById(R.id.tvActiveEmployees);
        tvInactiveEmployees = findViewById(R.id.tvInactiveEmployees);

        tvComparativeCurrentRevenue = findViewById(R.id.tvComparativeCurrentRevenue);
        tvComparativePreviousRevenue = findViewById(R.id.tvComparativePreviousRevenue);
        tvComparativeGrowthRate = findViewById(R.id.tvComparativeGrowthRate);
        tvComparativeDelta = findViewById(R.id.tvComparativeDelta);
        tvInvoiceSummary = findViewById(R.id.tvInvoiceSummary);
        tvInvoiceList = findViewById(R.id.tvInvoiceList);
        tvSmeHealth = findViewById(R.id.tvSmeHealth);
        tvSmeActions = findViewById(R.id.tvSmeActions);
    }

    private void setupToolbar() {
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(getString(R.string.reports_title));
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
    }

    private void setupChips() {
        setupHamburgerMenu();
        bindReportMenuButton(btnReportSales, "sales");
        bindReportMenuButton(btnReportInventory, "inventory");
        bindReportMenuButton(btnReportFinancial, "financial");
        bindReportMenuButton(btnReportEmployee, "employee");
        bindReportMenuButton(btnReportComparative, "comparative");
        bindReportMenuButton(btnReportInvoices, "invoices");
        bindReportMenuButton(btnReportSme, "sme");

        if (btnRangeAllTime != null) {
            btnRangeAllTime.setOnClickListener(v -> {
                selectedTimeRange = RANGE_ALL_TIME;
                updateTimeRangeButtons();
                loadReport();
            });
        }
        if (btnRangeToday != null) {
            btnRangeToday.setOnClickListener(v -> {
                selectedTimeRange = RANGE_TODAY;
                updateTimeRangeButtons();
                loadReport();
            });
        }
        if (btnRangeTimeline != null) {
            btnRangeTimeline.setOnClickListener(v -> pickTimelineStartDate());
        }
        updateTimeRangeButtons();
        updateReportMenuSelection();
    }

    private void bindReportMenuButton(MaterialButton button, String reportType) {
        if (button == null) return;
        button.setOnClickListener(v -> {
            selectedReportType = reportType;
            updateReportMenuSelection();
            loadReport();
            hideReportMenu();
        });
    }

    private void updateReportMenuSelection() {
        highlightMenuButton(btnReportSales, "sales".equals(selectedReportType));
        highlightMenuButton(btnReportInventory, "inventory".equals(selectedReportType));
        highlightMenuButton(btnReportFinancial, "financial".equals(selectedReportType));
        highlightMenuButton(btnReportEmployee, "employee".equals(selectedReportType));
        highlightMenuButton(btnReportComparative, "comparative".equals(selectedReportType));
        highlightMenuButton(btnReportInvoices, "invoices".equals(selectedReportType));
        highlightMenuButton(btnReportSme, "sme".equals(selectedReportType));
    }

    private void highlightMenuButton(MaterialButton button, boolean selected) {
        if (button == null) return;
        button.setAlpha(selected ? 1.0f : 0.66f);
    }

    private void updateTimeRangeButtons() {
        styleRangeButton(btnRangeAllTime, RANGE_ALL_TIME.equals(selectedTimeRange));
        styleRangeButton(btnRangeToday, RANGE_TODAY.equals(selectedTimeRange));
        styleRangeButton(btnRangeTimeline, RANGE_TIMELINE.equals(selectedTimeRange));
    }

    private void styleRangeButton(MaterialButton button, boolean selected) {
        if (button == null) return;
        button.setAlpha(selected ? 1.0f : 0.75f);
    }

    private void setupHamburgerMenu() {
        if (btnHamburger == null) return;
        btnHamburger.setOnClickListener(v -> toggleReportMenuFromHamburger());
        btnHamburger.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    dX = v.getX() - event.getRawX();
                    dY = v.getY() - event.getRawY();
                    return false;
                case android.view.MotionEvent.ACTION_MOVE:
                    v.setX(event.getRawX() + dX);
                    v.setY(event.getRawY() + dY);
                    if (reportSideMenu != null && reportSideMenu.getVisibility() == View.VISIBLE) {
                        positionMenuNearHamburger();
                    }
                    return true;
                default:
                    return false;
            }
        });
    }

    private void toggleReportMenuFromHamburger() {
        if (reportSideMenu == null) return;
        if (reportSideMenu.getVisibility() == View.VISIBLE) {
            hideReportMenu();
        } else {
            positionMenuNearHamburger();
            reportSideMenu.setVisibility(View.VISIBLE);
        }
    }

    private void hideReportMenu() {
        if (reportSideMenu != null) {
            reportSideMenu.setVisibility(View.GONE);
        }
    }

    private void positionMenuNearHamburger() {
        if (reportSideMenu == null || btnHamburger == null) return;
        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        int screenHeight = getResources().getDisplayMetrics().heightPixels;
        int margin = dpToPx(8);

        // Ensure menu is measured before positioning so width/height are accurate.
        reportSideMenu.measure(
                View.MeasureSpec.makeMeasureSpec(screenWidth, View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(screenHeight, View.MeasureSpec.AT_MOST)
        );
        int menuWidth = reportSideMenu.getMeasuredWidth();
        int menuHeight = reportSideMenu.getMeasuredHeight();

        float desiredX = btnHamburger.getX();
        float desiredY = btnHamburger.getY() + btnHamburger.getHeight() + margin; // below by default

        // If menu would overflow right edge, shift left.
        if (desiredX + menuWidth > screenWidth - margin) {
            desiredX = screenWidth - menuWidth - margin;
        }
        // If menu would overflow left edge, clamp.
        if (desiredX < margin) {
            desiredX = margin;
        }

        // If menu would overflow bottom, open above hamburger.
        if (desiredY + menuHeight > screenHeight - margin) {
            desiredY = btnHamburger.getY() - menuHeight - margin;
        }
        // If still too high, clamp to top.
        if (desiredY < margin) {
            desiredY = margin;
        }

        reportSideMenu.setX(desiredX);
        reportSideMenu.setY(desiredY);
    }

    private int dpToPx(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }

    private void setupButtons() {
        btnExportPdf.setOnClickListener(v -> exportToPdf());
        btnExportExcel.setOnClickListener(v -> exportToExcelCsv());
        btnShare.setOnClickListener(v -> shareCurrentReport());
    }

    private void shareCurrentReport() {
        exportToPdf(true);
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
            case "invoices": showInvoicesReport(); break;
            case "sme": showSmeInsightsReport(); break;
        }
    }

    private void loadBusinessLogoFromAccount() {
        if (prefsManager.getBusinessLogoBase64() != null || businessId <= 0) return;
        apiService.getBusinessLogo(businessId).enqueue(new retrofit2.Callback<Map<String, String>>() {
            @Override public void onResponse(retrofit2.Call<Map<String, String>> call,
                                             retrofit2.Response<Map<String, String>> response) {
                if (!response.isSuccessful() || response.body() == null) return;
                String logo = response.body().get("logoBase64");
                if (logo != null && !logo.isBlank()) prefsManager.setBusinessLogoBase64(logo);
            }
            @Override public void onFailure(retrofit2.Call<Map<String, String>> call, Throwable error) { }
        });
    }

    private void hideAllReportLayouts() {
        layoutSalesReport.setVisibility(View.GONE);
        layoutInventoryReport.setVisibility(View.GONE);
        layoutFinancialReport.setVisibility(View.GONE);
        layoutEmployeeReport.setVisibility(View.GONE);
        layoutComparativeReport.setVisibility(View.GONE);
        layoutInvoicesReport.setVisibility(View.GONE);
        layoutSmeReport.setVisibility(View.GONE);
    }

    private void showSalesReport() {
        layoutSalesReport.setVisibility(View.VISIBLE);
        tvReportTitle.setText(subshopMode ? "Subshop Sales Pulse" : "Sales Performance Report");
        tvReportSubtitle.setText(getTimeRangeText());
        loadSalesData();
    }

    private void showInventoryReport() {
        if (subshopMode) {
            showSalesReport();
            return;
        }
        layoutInventoryReport.setVisibility(View.VISIBLE);
        tvReportTitle.setText("Inventory Report");
        tvReportSubtitle.setText("Current Stock Levels");
        loadInventoryData();
    }

    private void showFinancialReport() {
        if (subshopMode) {
            showSmeInsightsReport();
            return;
        }
        layoutFinancialReport.setVisibility(View.VISIBLE);
        tvReportTitle.setText("Financial Report");
        tvReportSubtitle.setText(getTimeRangeText());
        loadFinancialData();
    }

    private void showEmployeeReport() {
        if (subshopMode) {
            showComparativeReport();
            return;
        }
        layoutEmployeeReport.setVisibility(View.VISIBLE);
        tvReportTitle.setText("Employee Report");
        tvReportSubtitle.setText("Current Status");
        loadEmployeeData();
    }

    private void showComparativeReport() {
        layoutComparativeReport.setVisibility(View.VISIBLE);
        tvReportTitle.setText(subshopMode ? "Subshop Trends" : getString(R.string.comparative_analysis));
        tvReportSubtitle.setText(subshopMode ? "Your momentum versus the previous period" : getString(R.string.period_over_period_comparison));
        loadComparativeData();
    }

    private void showInvoicesReport() {
        layoutInvoicesReport.setVisibility(View.VISIBLE);
        tvReportTitle.setText(subshopMode ? "Customer Ledger" : "Invoice Lab");
        tvReportSubtitle.setText(subshopMode ? "Who bought from this subshop and how often" : "Billing energy and ticket quality");
        loadInvoicesData();
    }

    private void showSmeInsightsReport() {
        layoutSmeReport.setVisibility(View.VISIBLE);
        tvReportTitle.setText(subshopMode ? "Subshop Momentum" : "Growth Pulse");
        tvReportSubtitle.setText(subshopMode ? "Personal performance signals for this subshop" : "What the business should lean into next");
        loadSmeInsightsData();
    }

    private String getTimeRangeText() {
        if (RANGE_ALL_TIME.equals(selectedTimeRange)) {
            return "All-time";
        }
        if (RANGE_TODAY.equals(selectedTimeRange)) {
            return "Today";
        }
        if (RANGE_TIMELINE.equals(selectedTimeRange) && selectedTimelineStart > 0 && selectedTimelineEnd >= selectedTimelineStart) {
            SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy", Locale.getDefault());
            return sdf.format(new Date(selectedTimelineStart)) + " - " + sdf.format(new Date(selectedTimelineEnd));
        }
        return getString(R.string.current_period);
    }

    private void loadComparativeData() {
        Call<List<SaleRecord>> call = (subshopMode && employeeId > 0)
                ? apiService.getSalesForEmployee(businessId, employeeId)
                : apiService.getSalesForBusiness(businessId);
        call.enqueue(new Callback<List<SaleRecord>>() {
            @Override
            public void onResponse(Call<List<SaleRecord>> call, Response<List<SaleRecord>> response) {
                if (!response.isSuccessful() || response.body() == null) {
                    resetComparativeViews();
                    return;
                }
                List<SaleRecord> allSales = response.body();
                long now = System.currentTimeMillis();
                long currentStart;
                long currentEnd;
                long previousStart;
                long previousEnd;

                if (RANGE_ALL_TIME.equals(selectedTimeRange)) {
                    currentStart = Long.MIN_VALUE;
                    currentEnd = now;
                    previousStart = Long.MIN_VALUE;
                    previousEnd = Long.MIN_VALUE;
                } else if (RANGE_TODAY.equals(selectedTimeRange)) {
                    Calendar c = Calendar.getInstance();
                    c.set(Calendar.HOUR_OF_DAY, 0);
                    c.set(Calendar.MINUTE, 0);
                    c.set(Calendar.SECOND, 0);
                    c.set(Calendar.MILLISECOND, 0);
                    currentStart = c.getTimeInMillis();
                    currentEnd = currentStart + 24L * 60 * 60 * 1000 - 1;
                    previousEnd = currentStart - 1;
                    previousStart = previousEnd - (24L * 60 * 60 * 1000) + 1;
                } else {
                    currentStart = selectedTimelineStart > 0 ? selectedTimelineStart : now;
                    currentEnd = selectedTimelineEnd >= currentStart ? selectedTimelineEnd : now;
                    long duration = (currentEnd - currentStart) + 1;
                    previousEnd = currentStart - 1;
                    previousStart = previousEnd - duration + 1;
                }

                comparativeCurrentRevenue = 0;
                comparativePreviousRevenue = 0;
                for (SaleRecord sale : allSales) {
                    Long ts = sale.getTimestampMillis();
                    if (ts == null) continue;
                    double amt = sale.getAmountPaidKes() != null ? sale.getAmountPaidKes() : 0;
                    if (ts >= currentStart && ts <= currentEnd) {
                        comparativeCurrentRevenue += amt;
                    } else if (previousEnd != Long.MIN_VALUE && ts >= previousStart && ts <= previousEnd) {
                        comparativePreviousRevenue += amt;
                    }
                }
                updateComparativeViews();
            }

            @Override
            public void onFailure(Call<List<SaleRecord>> call, Throwable t) {
                resetComparativeViews();
                Toast.makeText(ReportsActivity.this, getString(R.string.failed_to_load_sales_data), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void updateComparativeViews() {
        double delta = comparativeCurrentRevenue - comparativePreviousRevenue;
        double growthRate = comparativePreviousRevenue > 0
                ? (delta / comparativePreviousRevenue) * 100
                : (comparativeCurrentRevenue > 0 ? 100 : 0);
        if (tvComparativeCurrentRevenue != null) {
            tvComparativeCurrentRevenue.setText(String.format(Locale.getDefault(), "KES %.2f", comparativeCurrentRevenue));
        }
        if (tvComparativePreviousRevenue != null) {
            tvComparativePreviousRevenue.setText(String.format(Locale.getDefault(), "KES %.2f", comparativePreviousRevenue));
        }
        if (tvComparativeGrowthRate != null) {
            tvComparativeGrowthRate.setText(String.format(Locale.getDefault(), "%.2f%%", growthRate));
        }
        if (tvComparativeDelta != null) {
            tvComparativeDelta.setText(String.format(Locale.getDefault(), "KES %.2f", delta));
        }
    }

    private void resetComparativeViews() {
        comparativeCurrentRevenue = 0;
        comparativePreviousRevenue = 0;
        updateComparativeViews();
    }

    private void loadSalesData() {
        Call<List<SaleRecord>> call = (subshopMode && employeeId > 0)
                ? apiService.getSalesForEmployee(businessId, employeeId)
                : apiService.getSalesForBusiness(businessId);
        call.enqueue(new Callback<List<SaleRecord>>() {
            @Override
            public void onResponse(Call<List<SaleRecord>> call, Response<List<SaleRecord>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    List<SaleRecord> allSales = response.body();
                    currentSalesData = filterByTimeRange(allSales);

                    double totalRevenue = 0;
                    for (SaleRecord sale : currentSalesData) {
                        totalRevenue += sale.getAmountPaidKes() != null ? sale.getAmountPaidKes() : 0;
                    }

                    int salesCount = currentSalesData.size();
                    double averageSale = salesCount > 0 ? totalRevenue / salesCount : 0;

                    tvSalesCount.setText(String.valueOf(salesCount));
                    tvSalesRevenue.setText(String.format("KES %.2f", totalRevenue));
                    tvAverageSale.setText(String.format("KES %.2f", averageSale));

                    // Setup chart
                    setupSalesLineChart(currentSalesData);
                }
            }

            @Override
            public void onFailure(Call<List<SaleRecord>> call, Throwable t) {
                Toast.makeText(ReportsActivity.this, "Failed to load sales data", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void setupSalesLineChart(List<SaleRecord> sales) {
        if (salesLineChart == null || sales.isEmpty()) return;

        ArrayList<Entry> entries = new ArrayList<>();
        ArrayList<String> labels = new ArrayList<>();
        SimpleDateFormat dateFormat = new SimpleDateFormat("dd MMM", Locale.getDefault());

        for (int i = 0; i < sales.size(); i++) {
            SaleRecord sale = sales.get(i);
            Double amount = sale.getAmountPaidKes();
            entries.add(new Entry(i, amount != null ? amount.floatValue() : 0f));

            // Format date label
            Long timestamp = sale.getTimestampMillis();
            if (timestamp != null) {
                labels.add(dateFormat.format(timestamp));
            } else {
                labels.add("Sale " + (i + 1));
            }
        }

        LineDataSet dataSet = new LineDataSet(entries, "Sales Revenue (KES)");
        dataSet.setColor(Color.parseColor("#2196F3"));
        dataSet.setCircleColor(Color.parseColor("#2196F3"));
        dataSet.setLineWidth(2f);
        dataSet.setCircleRadius(4f);
        dataSet.setDrawValues(false);
        dataSet.setMode(LineDataSet.Mode.CUBIC_BEZIER);

        LineData lineData = new LineData(dataSet);
        salesLineChart.setData(lineData);
        salesLineChart.getDescription().setEnabled(false);
        salesLineChart.getXAxis().setValueFormatter(new IndexAxisValueFormatter(labels));
        salesLineChart.getXAxis().setGranularity(1f);
        salesLineChart.getXAxis().setLabelRotationAngle(-45);
        salesLineChart.animateX(1000);
        salesLineChart.invalidate();
    }

    private void loadInventoryData() {
        apiService.getAllProducts(businessId).enqueue(new Callback<List<Product>>() {
            @Override
            public void onResponse(Call<List<Product>> call, Response<List<Product>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    currentInventoryData = response.body();
                    int totalProducts = currentInventoryData.size();
                    int lowStockCount = 0;
                    String topProduct = "N/A";
                    int maxStock = 0;

                    Map<String, Integer> categoryStock = new HashMap<>();

                    for (Product product : currentInventoryData) {
                        Integer stock = product.getStock();
                        Integer lowStockPoint = product.getLowStockPoint();
                        String category = product.getCategory() != null ? product.getCategory() : "Uncategorized";

                        // Low stock check
                        if (stock != null && lowStockPoint != null && stock <= lowStockPoint) {
                            lowStockCount++;
                        }

                        // Top product by stock
                        if (stock != null && stock > maxStock) {
                            maxStock = stock;
                            topProduct = product.getName();
                        }

                        // Category aggregation
                        categoryStock.put(category, categoryStock.getOrDefault(category, 0) + (stock != null ? stock : 0));
                    }

                    tvTotalProducts.setText(String.valueOf(totalProducts));
                    tvLowStockProducts.setText(String.valueOf(lowStockCount));
                    tvTopProduct.setText(topProduct + " (" + maxStock + " units)");

                    // Setup charts
                    setupInventoryBarChart(currentInventoryData);
                    setupCategoryPieChart(categoryStock);
                }
            }

            @Override
            public void onFailure(Call<List<Product>> call, Throwable t) {
                Toast.makeText(ReportsActivity.this, "Failed to load inventory data", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void setupInventoryBarChart(List<Product> products) {
        if (inventoryBarChart == null || products.isEmpty()) return;

        ArrayList<BarEntry> entries = new ArrayList<>();
        ArrayList<String> labels = new ArrayList<>();

        // Show top 10 products by stock
        products.sort((p1, p2) -> {
            Integer stock1 = p1.getStock() != null ? p1.getStock() : 0;
            Integer stock2 = p2.getStock() != null ? p2.getStock() : 0;
            return stock2.compareTo(stock1);
        });

        int limit = Math.min(10, products.size());
        for (int i = 0; i < limit; i++) {
            Product product = products.get(i);
            Integer stock = product.getStock() != null ? product.getStock() : 0;
            entries.add(new BarEntry(i, stock));
            labels.add(product.getName());
        }

        BarDataSet dataSet = new BarDataSet(entries, "Stock Levels");
        dataSet.setColors(ColorTemplate.MATERIAL_COLORS);
        dataSet.setValueTextSize(10f);

        BarData barData = new BarData(dataSet);
        inventoryBarChart.setData(barData);
        inventoryBarChart.getDescription().setEnabled(false);
        inventoryBarChart.getXAxis().setValueFormatter(new IndexAxisValueFormatter(labels));
        inventoryBarChart.getXAxis().setGranularity(1f);
        inventoryBarChart.getXAxis().setLabelRotationAngle(-45);
        inventoryBarChart.animateY(1000);
        inventoryBarChart.invalidate();
    }

    private void setupCategoryPieChart(Map<String, Integer> categoryStock) {
        if (categoryPieChart == null || categoryStock.isEmpty()) return;

        ArrayList<PieEntry> entries = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : categoryStock.entrySet()) {
            entries.add(new PieEntry(entry.getValue(), entry.getKey()));
        }

        PieDataSet dataSet = new PieDataSet(entries, "Categories");
        dataSet.setColors(ColorTemplate.COLORFUL_COLORS);
        dataSet.setValueTextSize(12f);
        dataSet.setValueTextColor(Color.WHITE);

        PieData pieData = new PieData(dataSet);
        categoryPieChart.setData(pieData);
        categoryPieChart.getDescription().setEnabled(false);
        categoryPieChart.setDrawEntryLabels(true);
        categoryPieChart.setEntryLabelTextSize(10f);
        categoryPieChart.animateY(1000);
        categoryPieChart.invalidate();
    }

    private void loadFinancialData() {
        // Load revenue from sales
        Call<List<SaleRecord>> call = (subshopMode && employeeId > 0)
                ? apiService.getSalesForEmployee(businessId, employeeId)
                : apiService.getSalesForBusiness(businessId);
        call.enqueue(new Callback<List<SaleRecord>>() {
            @Override
            public void onResponse(Call<List<SaleRecord>> call, Response<List<SaleRecord>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    List<SaleRecord> filteredSales = filterByTimeRange(response.body());

                    currentRevenue = 0;
                    for (SaleRecord sale : filteredSales) {
                        currentRevenue += sale.getAmountPaidKes() != null ? sale.getAmountPaidKes() : 0;
                    }

                    tvTotalRevenue.setText(String.format("KES %.2f", currentRevenue));

                    // Now load expenses
                    loadExpensesData(currentRevenue, filteredSales);
                }
            }

            @Override
            public void onFailure(Call<List<SaleRecord>> call, Throwable t) {
                Toast.makeText(ReportsActivity.this, "Failed to load financial data", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void loadExpensesData(double totalRevenue, List<SaleRecord> salesData) {
        apiService.getAllExpenses(businessId).enqueue(new Callback<List<Expense>>() {
            @Override
            public void onResponse(Call<List<Expense>> call, Response<List<Expense>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    currentExpenseData = response.body();
                    currentExpenses = 0;
                    Map<String, Double> expensesByCategory = new HashMap<>();

                    for (Expense expense : currentExpenseData) {
                        double amount = expense.getAmount() != null ? expense.getAmount() : 0;
                        currentExpenses += amount;

                        String category = expense.getCategory() != null ? expense.getCategory() : "Other";
                        expensesByCategory.put(category, expensesByCategory.getOrDefault(category, 0.0) + amount);
                    }

                    double netProfit = totalRevenue - currentExpenses;
                    double profitMargin = totalRevenue > 0 ? (netProfit / totalRevenue) * 100 : 0;

                    tvTotalExpenses.setText(String.format("KES %.2f", currentExpenses));
                    tvNetProfit.setText(String.format("KES %.2f", netProfit));
                    tvProfitMargin.setText(String.format("%.2f%%", profitMargin));

                    // Setup charts
                    setupRevenueBarChart(salesData);
                    setupExpensePieChart(expensesByCategory);
                }
            }

            @Override
            public void onFailure(Call<List<Expense>> call, Throwable t) {
                Toast.makeText(ReportsActivity.this, "Failed to load expenses data", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void setupRevenueBarChart(List<SaleRecord> sales) {
        if (revenueBarChart == null || sales.isEmpty()) return;

        // Group sales by day
        Map<String, Double> dailyRevenue = new HashMap<>();
        SimpleDateFormat dateFormat = new SimpleDateFormat("dd MMM", Locale.getDefault());

        for (SaleRecord sale : sales) {
            Long timestamp = sale.getTimestampMillis();
            if (timestamp != null) {
                String date = dateFormat.format(timestamp);
                double amount = sale.getAmountPaidKes() != null ? sale.getAmountPaidKes() : 0;
                dailyRevenue.put(date, dailyRevenue.getOrDefault(date, 0.0) + amount);
            }
        }

        ArrayList<BarEntry> entries = new ArrayList<>();
        ArrayList<String> labels = new ArrayList<>(dailyRevenue.keySet());

        for (int i = 0; i < labels.size(); i++) {
            entries.add(new BarEntry(i, dailyRevenue.get(labels.get(i)).floatValue()));
        }

        BarDataSet dataSet = new BarDataSet(entries, "Daily Revenue (KES)");
        dataSet.setColor(Color.parseColor("#4CAF50"));
        dataSet.setValueTextSize(10f);

        BarData barData = new BarData(dataSet);
        revenueBarChart.setData(barData);
        revenueBarChart.getDescription().setEnabled(false);
        revenueBarChart.getXAxis().setValueFormatter(new IndexAxisValueFormatter(labels));
        revenueBarChart.getXAxis().setGranularity(1f);
        revenueBarChart.getXAxis().setLabelRotationAngle(-45);
        revenueBarChart.animateY(1000);
        revenueBarChart.invalidate();
    }

    private void setupExpensePieChart(Map<String, Double> expensesByCategory) {
        if (expensePieChart == null || expensesByCategory.isEmpty()) return;

        ArrayList<PieEntry> entries = new ArrayList<>();
        for (Map.Entry<String, Double> entry : expensesByCategory.entrySet()) {
            entries.add(new PieEntry(entry.getValue().floatValue(), entry.getKey()));
        }

        PieDataSet dataSet = new PieDataSet(entries, "Expense Categories");
        dataSet.setColors(ColorTemplate.JOYFUL_COLORS);
        dataSet.setValueTextSize(12f);
        dataSet.setValueTextColor(Color.WHITE);

        PieData pieData = new PieData(dataSet);
        expensePieChart.setData(pieData);
        expensePieChart.getDescription().setEnabled(false);
        expensePieChart.setDrawEntryLabels(true);
        expensePieChart.setEntryLabelTextSize(10f);
        expensePieChart.animateY(1000);
        expensePieChart.invalidate();
    }

    private void loadEmployeeData() {
        apiService.getAllEmployees(businessId).enqueue(new Callback<List<Employee>>() {
            @Override
            public void onResponse(Call<List<Employee>> call, Response<List<Employee>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    currentEmployeeData = response.body();
                    int totalEmployees = currentEmployeeData.size();
                    int activeCount = 0;
                    int inactiveCount = 0;

                    for (Employee emp : currentEmployeeData) {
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

    private void loadInvoicesData() {
        Call<List<SaleRecord>> call = (subshopMode && employeeId > 0)
                ? apiService.getSalesForEmployee(businessId, employeeId)
                : apiService.getSalesForBusiness(businessId);
        call.enqueue(new Callback<List<SaleRecord>>() {
            @Override
            public void onResponse(Call<List<SaleRecord>> call, Response<List<SaleRecord>> response) {
                if (!response.isSuccessful() || response.body() == null) {
                    tvInvoiceSummary.setText("Failed to load invoice data.");
                    tvInvoiceList.setText("No invoices available.");
                    return;
                }

                List<SaleRecord> invoices = filterByTimeRange(response.body());
                currentSalesData = invoices;
                currentInvoiceCount = invoices.size();

                double total = 0;
                double largestInvoice = 0;
                long latestSaleTime = 0L;
                Map<String, Double> customerSpend = new HashMap<>();
                Map<String, Integer> customerVisits = new HashMap<>();
                Map<String, Integer> productFlow = new HashMap<>();
                Map<String, Integer> paymentMix = new HashMap<>();

                for (SaleRecord sale : invoices) {
                    double amount = sale.getAmountPaidKes() != null ? sale.getAmountPaidKes() : 0;
                    total += amount;
                    largestInvoice = Math.max(largestInvoice, amount);

                    long ts = sale.getTimestampMillis() != null ? sale.getTimestampMillis() : 0L;
                    latestSaleTime = Math.max(latestSaleTime, ts);

                    String customer = safeLabel(sale.getCustomerName(), "Walk-in customer");
                    customerSpend.put(customer, customerSpend.getOrDefault(customer, 0.0) + amount);
                    customerVisits.put(customer, customerVisits.getOrDefault(customer, 0) + 1);

                    String product = safeLabel(sale.getProductName(), safeLabel(sale.getCategory(), "General item"));
                    int quantity = sale.getQuantity() != null ? sale.getQuantity() : 1;
                    productFlow.put(product, productFlow.getOrDefault(product, 0) + Math.max(quantity, 1));

                    String payment = safeLabel(sale.getPaymentMethod(), "Unknown");
                    paymentMix.put(payment, paymentMix.getOrDefault(payment, 0) + 1);
                }

                currentAverageInvoiceValue = currentInvoiceCount > 0 ? total / currentInvoiceCount : 0;
                int repeatCustomers = countRepeatCustomers(customerVisits);
                String bestCustomer = findTopDoubleKey(customerSpend);
                String leadProduct = findTopIntKey(productFlow);
                String leadPayment = findTopIntKey(paymentMix);
                String latestLabel = latestSaleTime > 0
                        ? new SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(new Date(latestSaleTime))
                        : "-";

                if (subshopMode) {
                    tvInvoiceSummary.setText(
                            "Customers served: " + customerVisits.size() +
                                    "\nCounter revenue: " + formatCurrency(total) +
                                    "\nAverage basket: " + formatCurrency(currentAverageInvoiceValue) +
                                    "\nRepeat buyers: " + repeatCustomers +
                                    "\nTop buyer: " + bestCustomer +
                                    "\nLast sale: " + latestLabel
                    );
                } else {
                    tvInvoiceSummary.setText(
                            "Invoices issued: " + currentInvoiceCount +
                                    "\nRevenue captured: " + formatCurrency(total) +
                                    "\nAverage ticket: " + formatCurrency(currentAverageInvoiceValue) +
                                    "\nLargest invoice: " + formatCurrency(largestInvoice) +
                                    "\nRepeat customers: " + repeatCustomers +
                                    "\nLead payment: " + leadPayment
                    );
                }

                StringBuilder board = new StringBuilder();
                board.append(subshopMode ? "Customer board" : "Revenue board");
                if (!customerSpend.isEmpty()) {
                    board.append("\n");
                    appendTopCustomers(board, customerSpend, customerVisits, 4);
                }
                board.append("\n\n").append(subshopMode ? "Recent tickets" : "Latest invoices");

                if (invoices.isEmpty()) {
                    board.append("\nNo invoices in this period.");
                } else {
                    int limit = Math.min(6, invoices.size());
                    for (int i = 0; i < limit; i++) {
                        SaleRecord sale = invoices.get(i);
                        long ts = sale.getTimestampMillis() != null ? sale.getTimestampMillis() : 0L;
                        board.append("\n- ")
                                .append(ts > 0
                                        ? new SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()).format(new Date(ts))
                                        : "Unknown time")
                                .append(" | ")
                                .append(safeLabel(sale.getCustomerName(), "Walk-in customer"))
                                .append(" | ")
                                .append(safeLabel(sale.getProductName(), safeLabel(sale.getCategory(), "General item")))
                                .append(" x")
                                .append(sale.getQuantity() != null ? Math.max(sale.getQuantity(), 1) : 1)
                                .append(" | ")
                                .append(safeLabel(sale.getPaymentMethod(), "Unknown"))
                                .append(" | ")
                                .append(formatCurrency(sale.getAmountPaidKes() != null ? sale.getAmountPaidKes() : 0));
                    }
                    board.append("\n\nHot item: ").append(leadProduct);
                }

                tvInvoiceList.setText(board.toString());
            }

            @Override
            public void onFailure(Call<List<SaleRecord>> call, Throwable t) {
                tvInvoiceSummary.setText("Failed to load invoice data.");
                tvInvoiceList.setText("No invoices available.");
            }
        });
    }

    private void loadSmeInsightsData() {
        Call<List<SaleRecord>> salesCall = (subshopMode && employeeId > 0)
                ? apiService.getSalesForEmployee(businessId, employeeId)
                : apiService.getSalesForBusiness(businessId);

        salesCall.enqueue(new Callback<List<SaleRecord>>() {
            @Override
            public void onResponse(Call<List<SaleRecord>> call, Response<List<SaleRecord>> salesResp) {
                if (!salesResp.isSuccessful() || salesResp.body() == null) {
                    tvSmeHealth.setText("Failed to calculate SME insights.");
                    tvSmeActions.setText("Try refreshing the report.");
                    return;
                }
                List<SaleRecord> allSales = salesResp.body();
                List<SaleRecord> filteredSales = filterByTimeRange(allSales);
                double salesTotal = 0;
                Map<String, Double> paymentMix = new HashMap<>();
                Map<String, Double> categoryMix = new HashMap<>();
                Map<String, Integer> customerVisits = new HashMap<>();
                Map<String, Double> dailyRevenue = new LinkedHashMap<>();
                for (SaleRecord sale : filteredSales) {
                    double amt = sale.getAmountPaidKes() != null ? sale.getAmountPaidKes() : 0;
                    salesTotal += amt;
                    String method = safeLabel(sale.getPaymentMethod(), "Unknown");
                    paymentMix.put(method, paymentMix.getOrDefault(method, 0.0) + amt);
                    String category = safeLabel(sale.getCategory(), "General");
                    categoryMix.put(category, categoryMix.getOrDefault(category, 0.0) + amt);
                    String customer = safeLabel(sale.getCustomerName(), "Walk-in customer");
                    customerVisits.put(customer, customerVisits.getOrDefault(customer, 0) + 1);
                    long ts = sale.getTimestampMillis() != null ? sale.getTimestampMillis() : 0L;
                    String dayLabel = ts > 0
                            ? new SimpleDateFormat("dd MMM", Locale.getDefault()).format(new Date(ts))
                            : "Unknown day";
                    dailyRevenue.put(dayLabel, dailyRevenue.getOrDefault(dayLabel, 0.0) + amt);
                }
                final double finalSalesTotal = salesTotal;
                final long[] comparisonWindow = resolveComparisonWindow(allSales);
                final double previousRevenue = sumSalesBetween(allSales, comparisonWindow[2], comparisonWindow[3]);
                final int transactionCount = filteredSales.size();
                final int uniqueCustomers = customerVisits.size();
                final int repeatCustomers = countRepeatCustomers(customerVisits);
                final double averageTicket = transactionCount > 0 ? finalSalesTotal / transactionCount : 0;
                final double momentumPercent = previousRevenue > 0
                        ? ((finalSalesTotal - previousRevenue) / previousRevenue) * 100
                        : (finalSalesTotal > 0 ? 100 : 0);
                final String dominantPayment = findTopDoubleKey(paymentMix);
                final String dominantCategory = findTopDoubleKey(categoryMix);
                final String strongestDay = findTopDoubleKey(dailyRevenue);

                if (subshopMode) {
                    tvSmeHealth.setText(
                            "Revenue in focus: " + formatCurrency(finalSalesTotal) +
                                    "\nTransactions handled: " + transactionCount +
                                    "\nAverage basket: " + formatCurrency(averageTicket) +
                                    "\nCustomers served: " + uniqueCustomers +
                                    "\nRepeat buyers: " + repeatCustomers +
                                    "\nBest category: " + dominantCategory +
                                    "\nStrongest day: " + strongestDay
                    );

                    StringBuilder actions = new StringBuilder();
                    actions.append("Momentum vs previous period: ")
                            .append(String.format(Locale.getDefault(), "%.1f%%", momentumPercent))
                            .append("\n")
                            .append("Most used payment: ").append(dominantPayment);
                    if (averageTicket < 1000) {
                        actions.append("\n- Push bundles or add-on items to lift basket size.");
                    }
                    if (repeatCustomers == 0 && uniqueCustomers > 0) {
                        actions.append("\n- Build repeat traffic by following up with buyers who already trust this counter.");
                    }
                    if (finalSalesTotal < previousRevenue) {
                        actions.append("\n- Sales cooled down. Revisit the products that were strongest on ").append(strongestDay).append(".");
                    }
                    if (actions.toString().trim().equals(
                            ("Momentum vs previous period: "
                                    + String.format(Locale.getDefault(), "%.1f%%", momentumPercent)
                                    + "\nMost used payment: " + dominantPayment).trim())) {
                        actions.append("\n- Flow is healthy. Keep leaning into ").append(dominantCategory).append(" and protect the pace.");
                    }
                    tvSmeActions.setText(actions.toString().trim());
                    return;
                }

                apiService.getAllExpenses(businessId).enqueue(new Callback<List<Expense>>() {
                    @Override
                    public void onResponse(Call<List<Expense>> call, Response<List<Expense>> expResp) {
                        double expenseTotal = 0;
                        if (expResp.isSuccessful() && expResp.body() != null) {
                            currentExpenseData = expResp.body();
                            for (Expense expense : expResp.body()) {
                                long expenseTs = getExpenseTimestamp(expense);
                                if (isInSelectedRange(expenseTs)) {
                                    expenseTotal += expense.getAmount() != null ? expense.getAmount() : 0;
                                }
                            }
                        }
                        currentRevenue = finalSalesTotal;
                        currentExpenses = expenseTotal;
                        double net = finalSalesTotal - expenseTotal;
                        double burnRatio = finalSalesTotal > 0 ? (expenseTotal / finalSalesTotal) * 100 : 0;
                        double runway = expenseTotal > 0 ? (finalSalesTotal / expenseTotal) : 0;
                        double monthlyRunway = runway;

                        tvSmeHealth.setText(
                                "Revenue engine: " + formatCurrency(finalSalesTotal) +
                                        "\nExpense load: " + formatCurrency(expenseTotal) +
                                        "\nNet result: " + formatCurrency(net) +
                                        "\nTransactions: " + transactionCount +
                                        "\nRevenue momentum: " + String.format(Locale.getDefault(), "%.1f%%", momentumPercent) +
                                        "\nBest category: " + dominantCategory +
                                        "\nLead payment: " + dominantPayment
                        );

                        StringBuilder actions = new StringBuilder();
                        if (burnRatio > 80) actions.append("• Reduce overhead: expenses are high relative to revenue.\n");
                        if (net < 0) actions.append("• Prioritize cash collection and margin improvement this period.\n");
                        if (dominantPayment.equalsIgnoreCase("Cash")) actions.append("• Increase digital payments for easier reconciliation.\n");
                        if (monthlyRunway < 1.1) actions.append("• Build a buffer: current revenue barely covers expense flow.\n");
                        if (actions.length() == 0) {
                            actions.append("• Keep current strategy; performance is stable for the selected period.\n");
                            actions.append("• Consider reinvesting surplus into stock depth and customer retention.");
                        }
                        StringBuilder refinedActions = new StringBuilder();
                        if (burnRatio > 80) refinedActions.append("- Expenses are eating most of revenue. Trim overhead or raise basket value.\n");
                        if (net < 0) refinedActions.append("- This period is under water. Focus on cash collection and high-margin items.\n");
                        if ("Cash".equalsIgnoreCase(dominantPayment)) refinedActions.append("- Digital payments are low. Push easier non-cash checkout for cleaner reconciliation.\n");
                        if (runway < 1.1) refinedActions.append("- Revenue is barely covering expense flow. Build a cushion before expanding spend.\n");
                        if (momentumPercent > 10) refinedActions.append("- Demand is rising. Double down on ").append(dominantCategory).append(" while the pace is strong.\n");
                        if (repeatCustomers < Math.max(2, uniqueCustomers / 3)) refinedActions.append("- Customer loyalty is soft. Bring back buyers with follow-ups or bundles.\n");
                        if (refinedActions.length() == 0) {
                            refinedActions.append("- The business is stable in this range. Keep the same operating rhythm.\n");
                            refinedActions.append("- Reinvest surplus into stock depth, loyalty, and faster-moving categories.");
                        }
                        tvSmeActions.setText(refinedActions.toString().trim());
                    }

                    @Override
                    public void onFailure(Call<List<Expense>> call, Throwable t) {
                        tvSmeHealth.setText("Revenue: KES " + String.format(Locale.getDefault(), "%.2f", finalSalesTotal));
                        tvSmeActions.setText("• Could not load expenses. Try refreshing for full insights.");
                    }
                });
            }

            @Override
            public void onFailure(Call<List<SaleRecord>> call, Throwable t) {
                tvSmeHealth.setText("Failed to calculate SME insights.");
                tvSmeActions.setText("Try refreshing the report.");
            }
        });
    }

    private String safeLabel(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value.trim();
    }

    private String formatCurrency(double value) {
        return "KES " + String.format(Locale.getDefault(), "%.2f", value);
    }

    private String findTopDoubleKey(Map<String, Double> values) {
        String bestKey = "-";
        double bestValue = Double.MIN_VALUE;
        for (Map.Entry<String, Double> entry : values.entrySet()) {
            double candidate = entry.getValue() != null ? entry.getValue() : 0;
            if (candidate > bestValue) {
                bestValue = candidate;
                bestKey = entry.getKey();
            }
        }
        return bestKey;
    }

    private String findTopIntKey(Map<String, Integer> values) {
        String bestKey = "-";
        int bestValue = Integer.MIN_VALUE;
        for (Map.Entry<String, Integer> entry : values.entrySet()) {
            int candidate = entry.getValue() != null ? entry.getValue() : 0;
            if (candidate > bestValue) {
                bestValue = candidate;
                bestKey = entry.getKey();
            }
        }
        return bestKey;
    }

    private void appendTopCustomers(StringBuilder board, Map<String, Double> spend, Map<String, Integer> visits, int limit) {
        List<Map.Entry<String, Double>> ranked = new ArrayList<>(spend.entrySet());
        ranked.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
        int count = Math.min(limit, ranked.size());
        for (int i = 0; i < count; i++) {
            Map.Entry<String, Double> entry = ranked.get(i);
            String customer = entry.getKey();
            board.append("- ")
                    .append(customer)
                    .append(": ")
                    .append(visits.getOrDefault(customer, 0))
                    .append(" visit")
                    .append(visits.getOrDefault(customer, 0) == 1 ? "" : "s")
                    .append(" | ")
                    .append(formatCurrency(entry.getValue()))
                    .append(i == count - 1 ? "" : "\n");
        }
    }

    private int countRepeatCustomers(Map<String, Integer> customerVisits) {
        int repeatCustomers = 0;
        for (Integer visits : customerVisits.values()) {
            if (visits != null && visits > 1) {
                repeatCustomers++;
            }
        }
        return repeatCustomers;
    }

    private long[] resolveComparisonWindow(List<SaleRecord> allSales) {
        long currentStart;
        long currentEnd;

        if (RANGE_TODAY.equals(selectedTimeRange)) {
            Calendar c = Calendar.getInstance();
            c.set(Calendar.HOUR_OF_DAY, 0);
            c.set(Calendar.MINUTE, 0);
            c.set(Calendar.SECOND, 0);
            c.set(Calendar.MILLISECOND, 0);
            currentStart = c.getTimeInMillis();
            currentEnd = currentStart + 24L * 60 * 60 * 1000 - 1;
        } else if (RANGE_TIMELINE.equals(selectedTimeRange)
                && selectedTimelineStart > 0
                && selectedTimelineEnd >= selectedTimelineStart) {
            currentStart = selectedTimelineStart;
            currentEnd = selectedTimelineEnd;
        } else {
            long latestTimestamp = System.currentTimeMillis();
            for (SaleRecord sale : allSales) {
                Long ts = sale.getTimestampMillis();
                if (ts != null && ts > latestTimestamp) {
                    latestTimestamp = ts;
                }
            }
            currentEnd = latestTimestamp;
            currentStart = currentEnd - (30L * 24 * 60 * 60 * 1000) + 1;
        }

        long duration = Math.max(1L, currentEnd - currentStart + 1);
        long previousEnd = currentStart - 1;
        long previousStart = previousEnd - duration + 1;
        return new long[] { currentStart, currentEnd, previousStart, previousEnd };
    }

    private double sumSalesBetween(List<SaleRecord> sales, long start, long end) {
        double total = 0;
        for (SaleRecord sale : sales) {
            Long ts = sale.getTimestampMillis();
            if (ts != null && ts >= start && ts <= end) {
                total += sale.getAmountPaidKes() != null ? sale.getAmountPaidKes() : 0;
            }
        }
        return total;
    }

    private long getExpenseTimestamp(Expense expense) {
        if (expense == null) return 0L;
        long createdAtTs = com.example.sbms.utils.TimestampParser.parseToMillis(expense.getCreatedAt());
        if (createdAtTs > 0) return createdAtTs;
        String expenseDate = expense.getExpenseDate();
        if (expenseDate == null || expenseDate.trim().isEmpty()) return 0L;
        try {
            Date parsed = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).parse(expenseDate.trim());
            return parsed != null ? parsed.getTime() : 0L;
        } catch (Exception ignored) {
            return 0L;
        }
    }

    private boolean isInSelectedRange(long timestamp) {
        if (timestamp <= 0) return RANGE_ALL_TIME.equals(selectedTimeRange);
        if (RANGE_ALL_TIME.equals(selectedTimeRange)) {
            return true;
        }
        long startTime;
        long endTime;
        if (RANGE_TODAY.equals(selectedTimeRange)) {
            Calendar c = Calendar.getInstance();
            c.set(Calendar.HOUR_OF_DAY, 0);
            c.set(Calendar.MINUTE, 0);
            c.set(Calendar.SECOND, 0);
            c.set(Calendar.MILLISECOND, 0);
            startTime = c.getTimeInMillis();
            endTime = startTime + 24L * 60 * 60 * 1000 - 1;
        } else {
            startTime = selectedTimelineStart;
            endTime = selectedTimelineEnd;
        }
        return timestamp >= startTime && timestamp <= endTime;
    }

    private List<SaleRecord> filterByTimeRange(List<SaleRecord> allSales) {
        List<SaleRecord> filtered = new ArrayList<>();

        if (RANGE_ALL_TIME.equals(selectedTimeRange)) {
            for (SaleRecord sale : allSales) {
                if (sale.getTimestampMillis() != null) {
                    filtered.add(sale);
                }
            }
            return filtered;
        }

        long startTime;
        long endTime;
        if (RANGE_TODAY.equals(selectedTimeRange)) {
            Calendar c = Calendar.getInstance();
            c.set(Calendar.HOUR_OF_DAY, 0);
            c.set(Calendar.MINUTE, 0);
            c.set(Calendar.SECOND, 0);
            c.set(Calendar.MILLISECOND, 0);
            startTime = c.getTimeInMillis();
            endTime = startTime + 24L * 60 * 60 * 1000 - 1;
        } else {
            startTime = selectedTimelineStart;
            endTime = selectedTimelineEnd;
        }

        for (SaleRecord sale : allSales) {
            Long timestamp = sale.getTimestampMillis();
            if (timestamp != null && timestamp >= startTime && timestamp <= endTime) {
                filtered.add(sale);
            }
        }
        return filtered;
    }

    private void pickTimelineStartDate() {
        Calendar startCal = Calendar.getInstance();
        DatePickerDialog startPicker = new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {
                    Calendar s = Calendar.getInstance();
                    s.set(year, month, dayOfMonth, 0, 0, 0);
                    s.set(Calendar.MILLISECOND, 0);
                    pickTimelineEndDate(s.getTimeInMillis());
                },
                startCal.get(Calendar.YEAR),
                startCal.get(Calendar.MONTH),
                startCal.get(Calendar.DAY_OF_MONTH)
        );
        startPicker.setTitle("Select timeline start date");
        startPicker.show();
    }

    private void pickTimelineEndDate(long startMillis) {
        Calendar endCal = Calendar.getInstance();
        DatePickerDialog endPicker = new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {
                    Calendar e = Calendar.getInstance();
                    e.set(year, month, dayOfMonth, 23, 59, 59);
                    e.set(Calendar.MILLISECOND, 999);
                    long endMillis = e.getTimeInMillis();
                    if (endMillis < startMillis) {
                        Toast.makeText(this, "End date cannot be before start date", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    selectedTimeRange = RANGE_TIMELINE;
                    selectedTimelineStart = startMillis;
                    selectedTimelineEnd = endMillis;
                    updateTimeRangeButtons();
                    loadReport();
                },
                endCal.get(Calendar.YEAR),
                endCal.get(Calendar.MONTH),
                endCal.get(Calendar.DAY_OF_MONTH)
        );
        endPicker.setTitle("Select timeline end date");
        endPicker.getDatePicker().setMinDate(startMillis);
        endPicker.show();
    }

    private void exportToPdf() {
        exportToPdf(false);
    }

    private void exportToPdf(boolean shareAfterSave) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.KITKAT) {
            Toast.makeText(this, "PDF export requires Android 4.4+", Toast.LENGTH_SHORT).show();
            return;
        }

        try {
            PdfDocument document = new PdfDocument();
            PdfDocument.PageInfo pageInfo = new PdfDocument.PageInfo.Builder(595, 842, 1).create();
            PdfDocument.Page page = document.startPage(pageInfo);

            Canvas canvas = page.getCanvas();
            Paint headerBg = new Paint();
            headerBg.setColor(Color.parseColor("#4F46E5"));
            canvas.drawRect(0, 0, 595, 120, headerBg);

            Bitmap logo = loadReportLogoBitmap();
            if (logo != null) {
                Bitmap scaled = Bitmap.createScaledBitmap(logo, 56, 56, true);
                canvas.drawBitmap(scaled, 24, 28, null);
            }

            Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            titlePaint.setTextSize(22);
            titlePaint.setColor(Color.WHITE);
            titlePaint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            drawCenteredText(canvas, tvReportTitle.getText().toString(), 297.5f, 52f, titlePaint);

            Paint subtitlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            subtitlePaint.setTextSize(13);
            subtitlePaint.setColor(Color.parseColor("#E0E7FF"));
            drawCenteredText(canvas, tvReportSubtitle.getText().toString(), 297.5f, 78f, subtitlePaint);

            Paint metaPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            metaPaint.setTextSize(11);
            metaPaint.setColor(Color.parseColor("#C7D2FE"));
            String generated = "Generated " + new SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
                    .format(System.currentTimeMillis());
            drawCenteredText(canvas, generated, 297.5f, 100f, metaPaint);

            int y = 145;
            Paint cardPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            cardPaint.setColor(Color.parseColor("#F8FAFC"));
            Paint metricPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            metricPaint.setTextSize(12);
            metricPaint.setColor(Color.parseColor("#334155"));
            Paint valuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            valuePaint.setTextSize(14);
            valuePaint.setColor(Color.parseColor("#0F172A"));
            valuePaint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);

            LinkedHashMap<String, String> metrics = collectCurrentReportMetrics();
            for (Map.Entry<String, String> entry : metrics.entrySet()) {
                canvas.drawRoundRect(24, y, 571, y + 44, 12, 12, cardPaint);
                canvas.drawText(entry.getKey(), 38, y + 18, metricPaint);
                canvas.drawText(entry.getValue(), 38, y + 36, valuePaint);
                y += 54;
                if (y > 620) break;
            }

            Bitmap chartBitmap = getActiveReportChartBitmap();
            if (chartBitmap != null) {
                int chartTop = Math.max(y + 8, 470);
                Bitmap scaledChart = Bitmap.createScaledBitmap(chartBitmap, 520, 220, true);
                Paint chartCard = new Paint(Paint.ANTI_ALIAS_FLAG);
                chartCard.setColor(Color.parseColor("#EEF2FF"));
                canvas.drawRoundRect(30, chartTop - 8, 565, chartTop + 228, 12, 12, chartCard);
                canvas.drawBitmap(scaledChart, 38, chartTop, null);
            }

            Paint footerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            footerPaint.setTextSize(10);
            footerPaint.setColor(Color.parseColor("#64748B"));
            canvas.drawText("SBMS Smart Report Export", 24, 820, footerPaint);

            document.finishPage(page);

            String fileName = selectedReportType + "_report_" + System.currentTimeMillis() + ".pdf";
            ByteArrayOutputStream pdfBytes = new ByteArrayOutputStream();
            document.writeTo(pdfBytes);
            document.close();
            Uri savedUri = saveReportFile(fileName, "application/pdf", pdfBytes.toByteArray());
            if (shareAfterSave) {
                Intent share = new Intent(Intent.ACTION_SEND);
                share.setType("application/pdf");
                share.putExtra(Intent.EXTRA_SUBJECT, tvReportTitle.getText().toString());
                share.putExtra(Intent.EXTRA_STREAM, savedUri);
                share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(Intent.createChooser(share, "Share business report"));
            }
            Toast.makeText(this, "PDF saved to Downloads/SBMS_Reports/" + fileName, Toast.LENGTH_LONG).show();

        } catch (IOException e) {
            e.printStackTrace();
            Toast.makeText(this, "Error creating PDF: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void exportToExcelCsv() {
        try {
            String fileName = selectedReportType + "_report_" + System.currentTimeMillis() + ".csv";
            ByteArrayOutputStream csvBytes = new ByteArrayOutputStream();
            OutputStreamWriter writer = new OutputStreamWriter(csvBytes, java.nio.charset.StandardCharsets.UTF_8);

            writer.write("SBMS Report Export\n");
            writer.write("Report Type," + csv(tvReportTitle.getText().toString()) + "\n");
            writer.write("Period," + csv(tvReportSubtitle.getText().toString()) + "\n");
            writer.write("Generated At," + csv(new SimpleDateFormat("dd MMM yyyy HH:mm", Locale.getDefault()).format(System.currentTimeMillis())) + "\n");
            writer.write("\n");
            writer.write("Metric,Value\n");

            LinkedHashMap<String, String> metrics = collectCurrentReportMetrics();
            for (Map.Entry<String, String> entry : metrics.entrySet()) {
                writer.write(csv(entry.getKey()) + "," + csv(entry.getValue()) + "\n");
            }

            if ("invoices".equals(selectedReportType) && currentSalesData != null && !currentSalesData.isEmpty()) {
                writer.write("\n");
                writer.write("Invoice No,Customer,Amount (KES),Date,Payment Method\n");
                int limit = Math.min(40, currentSalesData.size());
                SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
                for (int i = 0; i < limit; i++) {
                    SaleRecord s = currentSalesData.get(i);
                    String invoiceNo = "INV-" + (s.getId() != null ? s.getId() : (i + 1));
                    String customer = s.getCustomerName() == null ? "Walk-in" : s.getCustomerName();
                    String amount = String.format(Locale.getDefault(), "%.2f", s.getAmountPaidKes() != null ? s.getAmountPaidKes() : 0);
                    String date = s.getTimestampMillis() != null ? sdf.format(new Date(s.getTimestampMillis())) : "-";
                    String method = s.getPaymentMethod() == null ? "-" : s.getPaymentMethod();
                    writer.write(csv(invoiceNo) + "," + csv(customer) + "," + csv(amount) + "," + csv(date) + "," + csv(method) + "\n");
                }
            }
            writer.flush();
            writer.close();
            saveReportFile(fileName, "text/csv", csvBytes.toByteArray());
            Toast.makeText(this, getString(R.string.excel_saved_message, fileName), Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, getString(R.string.error_creating_excel, e.getMessage()), Toast.LENGTH_SHORT).show();
        }
    }

    private Uri saveReportFile(String fileName, String mimeType, byte[] data) throws IOException {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContentValues values = new ContentValues();
            values.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
            values.put(MediaStore.Downloads.MIME_TYPE, mimeType);
            values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/SBMS_Reports");
            values.put(MediaStore.Downloads.IS_PENDING, 1);
            Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
            if (uri == null) throw new IOException("Could not create the report file");
            try (OutputStream output = getContentResolver().openOutputStream(uri)) {
                if (output == null) throw new IOException("Could not open the report file");
                output.write(data);
            }
            ContentValues ready = new ContentValues();
            ready.put(MediaStore.Downloads.IS_PENDING, 0);
            getContentResolver().update(uri, ready, null, null);
            return uri;
        }
        File directory = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "SBMS_Reports");
        if (!directory.exists() && !directory.mkdirs()) throw new IOException("Could not create the reports folder");
        File file = new File(directory, fileName);
        try (FileOutputStream output = new FileOutputStream(file)) { output.write(data); }
        return androidx.core.content.FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", file);
    }

    private LinkedHashMap<String, String> collectCurrentReportMetrics() {
        LinkedHashMap<String, String> map = new LinkedHashMap<>();
        switch (selectedReportType) {
            case "sales":
                map.put("Total Sales", String.valueOf(tvSalesCount.getText()));
                map.put("Revenue", String.valueOf(tvSalesRevenue.getText()));
                map.put("Average Sale", String.valueOf(tvAverageSale.getText()));
                break;
            case "inventory":
                map.put("Total Products", String.valueOf(tvTotalProducts.getText()));
                map.put("Low Stock Items", String.valueOf(tvLowStockProducts.getText()));
                map.put("Top Product", String.valueOf(tvTopProduct.getText()));
                break;
            case "financial":
                map.put("Revenue", String.valueOf(tvTotalRevenue.getText()));
                map.put("Expenses", String.valueOf(tvTotalExpenses.getText()));
                map.put("Net Profit", String.valueOf(tvNetProfit.getText()));
                map.put("Profit Margin", String.valueOf(tvProfitMargin.getText()));
                break;
            case "employee":
                map.put("Total Employees", String.valueOf(tvTotalEmployees.getText()));
                map.put("Active Employees", String.valueOf(tvActiveEmployees.getText()));
                map.put("Inactive Employees", String.valueOf(tvInactiveEmployees.getText()));
                break;
            case "comparative":
                map.put("Current Revenue", "KES " + String.format(Locale.getDefault(), "%.2f", comparativeCurrentRevenue));
                map.put("Previous Revenue", "KES " + String.format(Locale.getDefault(), "%.2f", comparativePreviousRevenue));
                map.put("Growth Rate", String.valueOf(tvComparativeGrowthRate.getText()));
                map.put("Revenue Difference", String.valueOf(tvComparativeDelta.getText()));
                break;
            case "invoices":
                map.put("Invoices Issued", String.valueOf(currentInvoiceCount));
                map.put("Average Invoice", "KES " + String.format(Locale.getDefault(), "%.2f", currentAverageInvoiceValue));
                map.put("Summary", String.valueOf(tvInvoiceSummary.getText()).replace("\n", " | "));
                break;
            case "sme":
                map.put("SME Health", String.valueOf(tvSmeHealth.getText()).replace("\n", " | "));
                map.put("Recommended Actions", String.valueOf(tvSmeActions.getText()).replace("\n", " | "));
                break;
        }
        return map;
    }

    private String csv(String value) {
        if (value == null) return "\"\"";
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    private void drawCenteredText(Canvas canvas, String text, float centerX, float y, Paint paint) {
        if (text == null) return;
        float textWidth = paint.measureText(text);
        canvas.drawText(text, centerX - (textWidth / 2f), y, paint);
    }

    private Bitmap loadReportLogoBitmap() {
        try {
            Bitmap savedBitmap = com.example.sbms.utils.BusinessLogoUtil.decodeBitmap(
                    prefsManager.getBusinessLogoBase64());
            if (savedBitmap != null) return savedBitmap;
            String logoUri = prefsManager.getLogoUri();
            if (logoUri == null || logoUri.trim().isEmpty()) return null;
            Uri uri = Uri.parse(logoUri);
            InputStream in = getContentResolver().openInputStream(uri);
            if (in == null) return null;
            Bitmap bmp = BitmapFactory.decodeStream(in);
            in.close();
            return bmp;
        } catch (Exception ignored) {
            return null;
        }
    }

    private Bitmap getActiveReportChartBitmap() {
        View candidate = null;
        if ("sales".equals(selectedReportType) && salesLineChart != null) candidate = salesLineChart;
        else if ("inventory".equals(selectedReportType) && inventoryBarChart != null) candidate = inventoryBarChart;
        else if ("financial".equals(selectedReportType) && revenueBarChart != null) candidate = revenueBarChart;

        if (candidate == null || candidate.getWidth() <= 0 || candidate.getHeight() <= 0) return null;
        Bitmap bitmap = Bitmap.createBitmap(candidate.getWidth(), candidate.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bitmap);
        candidate.draw(c);
        return bitmap;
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
