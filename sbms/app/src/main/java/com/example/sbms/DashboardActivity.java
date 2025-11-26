package com.example.sbms;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.MenuItem;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;

import com.example.sbms.api.ApiClient;
import com.example.sbms.api.ApiService;
import com.example.sbms.model.Cashflow;
import com.example.sbms.utils.LanguageHelper;
import com.example.sbms.utils.PreferencesManager;
import com.example.sbms.utils.ThemeHelper;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.navigation.NavigationView;
import com.google.android.material.tabs.TabLayout;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class DashboardActivity extends AppCompatActivity implements NavigationView.OnNavigationItemSelectedListener {

    private DrawerLayout drawerLayout;
    private NavigationView navigationView;
    private Toolbar toolbar;
    private BottomNavigationView bottomNav;
    private FloatingActionButton fabChatbot;

    private MaterialCardView cardSales, cardInventory, cardExpenses, cardCashFlow, cardEmployees;
    private TextView tvSalesAmount, tvInventoryCount, tvExpensesAmount, tvCashFlowAmount;
    private TextView tvEmployeesCount, tvActiveEmployeesLabel;
    private TextView tvWelcomeMessage, tvUserRole;
    private ChipGroup chipTimeRange;
    private TabLayout tabLayout;
    private com.example.sbms.view.SalesChartView salesChartView;

    private PreferencesManager prefsManager;
    private ApiService apiService;
    private boolean isAdminUser = true;
    private String userName;
    private String businessName;
    private String userEmail;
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

        try {
            setContentView(R.layout.activity_dashboard);
        } catch (Exception e) {
            android.util.Log.e("DashboardActivity", "Error setting content view: " + e.getMessage());
            e.printStackTrace();
            Toast.makeText(this, "Error loading dashboard: " + e.getMessage(), Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        apiService = ApiClient.getRetrofitInstance().create(ApiService.class);

        // Get user data from Intent or SharedPreferences
        getUserData();

        initViews();
        setupToolbar();
        setupNavigation();
        setupDashboard();
        setupBackPressed();
        loadDashboardData();

        // Load monthly cashflow
        loadMonthlyCashflow();
    }

    private void getUserData() {
        // First try to get data from Intent (from login/register)
        Intent intent = getIntent();
        businessName = intent.getStringExtra("business_name");
        userName = intent.getStringExtra("owner_name");
        userEmail = intent.getStringExtra("email");
        businessId = intent.getLongExtra("business_id", -1L);

        // If not available from Intent, try PreferencesManager
        if (businessName == null || userName == null || businessId == -1L) {
            businessName = prefsManager.getBusinessName();
            userName = prefsManager.getOwnerName();
            userEmail = "";
            businessId = prefsManager.getBusinessId();
        } else {
            // Save to PreferencesManager for future use
            prefsManager.setBusinessId(businessId);
            prefsManager.setBusinessName(businessName);
            prefsManager.setOwnerName(userName);
        }

        // Extract first name from full name for dashboard display
        String[] nameParts = userName != null ? userName.split(" ") : new String[]{"User"};
        String firstName = nameParts.length > 0 ? nameParts[0] : userName;

        // Update business name to show as "FirstName Tech Business Dashboard"
        if (businessName != null && !businessName.isEmpty()) {
            if (!businessName.toLowerCase().contains("dashboard")) {
                businessName = businessName + " Dashboard";
            }
        } else {
            businessName = firstName + " Tech Business Dashboard";
        }
    }

    private void initViews() {
        try {
            drawerLayout = findViewById(R.id.drawerLayout);
            navigationView = findViewById(R.id.navigationView);
            toolbar = findViewById(R.id.toolbar);
            bottomNav = findViewById(R.id.bottomNav);
            fabChatbot = findViewById(R.id.fabChatbot);

            cardSales = findViewById(R.id.cardSales);
            cardInventory = findViewById(R.id.cardInventory);
            cardExpenses = findViewById(R.id.cardExpenses);
            cardCashFlow = findViewById(R.id.cardCashFlow);
            cardEmployees = findViewById(R.id.cardEmployees);

            tvSalesAmount = findViewById(R.id.tvSalesAmount);
            tvInventoryCount = findViewById(R.id.tvInventoryCount);
            tvExpensesAmount = findViewById(R.id.tvExpensesAmount);
            tvCashFlowAmount = findViewById(R.id.tvCashFlowAmount);
            tvEmployeesCount = findViewById(R.id.tvEmployeesCount);
            tvActiveEmployeesLabel = findViewById(R.id.tvActiveEmployeesLabel);
            tvWelcomeMessage = findViewById(R.id.tvWelcomeMessage);
            tvUserRole = findViewById(R.id.tvUserRole);

            chipTimeRange = findViewById(R.id.chipTimeRange);
            tabLayout = findViewById(R.id.tabLayout);
            salesChartView = findViewById(R.id.salesChartView);

            // Log which views are null
            android.util.Log.d("DashboardActivity", "drawerLayout: " + (drawerLayout != null));
            android.util.Log.d("DashboardActivity", "navigationView: " + (navigationView != null));
            android.util.Log.d("DashboardActivity", "toolbar: " + (toolbar != null));

            // Setup lists: recent transactions and low stock
            androidx.recyclerview.widget.RecyclerView rvRecent = findViewById(R.id.rvRecentTransactions);
            androidx.recyclerview.widget.RecyclerView rvLow = findViewById(R.id.rvLowStockItems);
            if (rvRecent != null) {
                rvRecent.setAdapter(new com.example.sbms.adapter.SimpleListAdapter());
            }
            if (rvLow != null) {
                rvLow.setAdapter(new com.example.sbms.adapter.SimpleListAdapter());
            }
        } catch (Exception e) {
            android.util.Log.e("DashboardActivity", "Error in initViews: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void setupToolbar() {
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(businessName);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
    }

    private void setupNavigation() {
        // Check if drawer layout exists
        if (drawerLayout != null && navigationView != null) {
            ActionBarDrawerToggle toggle = new ActionBarDrawerToggle(
                    this, drawerLayout, toolbar, R.string.navigation_drawer_open, R.string.navigation_drawer_close);
            drawerLayout.addDrawerListener(toggle);
            toggle.syncState();

            navigationView.setNavigationItemSelectedListener(this);
        }

        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_home) showHomeTab();
            else if (id == R.id.nav_sales) showSalesTab();
            else if (id == R.id.nav_inventory) {
                Intent intent = new Intent(this, com.example.sbms.activity.InventoryActivity.class);
                intent.putExtra("business_id", businessId);
                startActivity(intent);
            }
            else if (id == R.id.nav_reports) showReportsTab();
            return true;
        });

        fabChatbot.setOnClickListener(v -> {
            startActivity(new android.content.Intent(this, ChatbotActivity.class));
        });

        // Pull-to-refresh
        androidx.swiperefreshlayout.widget.SwipeRefreshLayout swipe = findViewById(R.id.swipeDashboard);
        if (swipe != null) {
            swipe.setOnRefreshListener(() -> {
                loadDashboardData();
                loadMonthlyCashflow();
                int checkedId = chipTimeRange.getCheckedChipId();
                Chip chip = checkedId != -1 ? findViewById(checkedId) : null;
                updateChartForSelection(chip != null ? String.valueOf(chip.getText()) : "Daily");
                swipe.setRefreshing(false);
            });
        }
    }

    private void setupBackPressed() {
        // Use AndroidX OnBackPressedDispatcher instead of deprecated onBackPressed()
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (drawerLayout != null && drawerLayout.isDrawerOpen(GravityCompat.START)) {
                    drawerLayout.closeDrawer(GravityCompat.START);
                } else {
                    // Let system handle back press (will exit app)
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });
    }

    private void setupDashboard() {
        // Set welcome message
        if (tvWelcomeMessage != null) {
            String[] nameParts = userName != null ? userName.split(" ") : new String[]{"User"};
            String firstName = nameParts.length > 0 ? nameParts[0] : userName;
            tvWelcomeMessage.setText("Welcome back, " + firstName + "!");
        }
        if (tvUserRole != null) {
            tvUserRole.setText(isAdminUser ? "Admin" : "User");
        }

        // Setup time range chips
        if (chipTimeRange != null) {
            chipTimeRange.setOnCheckedStateChangeListener((group, checkedIds) -> {
                if (!checkedIds.isEmpty()) {
                    int id = checkedIds.get(0);
                    Chip chip = findViewById(id);
                    if (chip != null) {
                        updateChartForSelection(String.valueOf(chip.getText()));
                    }
                }
            });
        }

        // Setup tab layout
        if (tabLayout != null) {
            tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
                @Override
                public void onTabSelected(TabLayout.Tab tab) {
                    updateChartForTab(tab.getPosition());
                }
                @Override public void onTabUnselected(TabLayout.Tab tab) {}
                @Override public void onTabReselected(TabLayout.Tab tab) {}
            });
        }

        // Card click listeners
        if (cardSales != null) cardSales.setOnClickListener(v -> showSalesTab());
        if (cardInventory != null) cardInventory.setOnClickListener(v -> showInventoryTab());
        if (cardEmployees != null) {
            cardEmployees.setOnClickListener(v -> {
                Intent intent = new Intent(this, com.example.sbms.activity.EmployeesActivity.class);
                intent.putExtra("business_id", businessId);
                startActivity(intent);
            });
        }
        // Add click listeners for expenses and cashflow cards
        if (cardExpenses != null) {
            cardExpenses.setOnClickListener(v -> {
                Intent intent = new Intent(this, ExpensesActivity.class);
                intent.putExtra("business_id", businessId);
                startActivity(intent);
            });
        }
        if (cardCashFlow != null) {
            cardCashFlow.setOnClickListener(v -> {
                Toast.makeText(this, "Cashflow details", Toast.LENGTH_SHORT).show();
            });
        }
    }

    private void updateChartForSelection(String selection) {
        Toast.makeText(this, "Updating chart for: " + selection, Toast.LENGTH_SHORT).show();
    }

    private void updateChartForTab(int position) {
        Toast.makeText(this, "Tab " + position + " selected", Toast.LENGTH_SHORT).show();
    }

    private void loadDashboardData() {
        // Get today's start/end in milliseconds
        long now = System.currentTimeMillis();
        long start = now - (now % (24L * 60 * 60 * 1000));
        long end = start + (24L * 60 * 60 * 1000);

        // Use getTodaySales() API instead of local repository
        apiService.getTodaySales(businessId).enqueue(new Callback<java.util.List<com.example.sbms.model.SaleRecord>>() {
            @Override
            public void onResponse(Call<java.util.List<com.example.sbms.model.SaleRecord>> call,
                                   Response<java.util.List<com.example.sbms.model.SaleRecord>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    java.util.List<com.example.sbms.model.SaleRecord> todays = response.body();

                    // Sum up today's sales
                    java.math.BigDecimal sum = java.math.BigDecimal.ZERO;
                    for (com.example.sbms.model.SaleRecord s : todays) {
                        try {
                            sum = sum.add(new java.math.BigDecimal(s.getAmountPaidKes()));
                        } catch (Exception ignored) {}
                    }
                    tvSalesAmount.setText("KES " + sum.toPlainString());

                    // Update Recent Transactions list
                    androidx.recyclerview.widget.RecyclerView rvRecent = findViewById(R.id.rvRecentTransactions);
                    if (rvRecent != null && rvRecent.getAdapter() instanceof com.example.sbms.adapter.SimpleListAdapter) {
                        java.util.List<String> rows = new java.util.ArrayList<>();
                        for (com.example.sbms.model.SaleRecord s : todays) {
                            String row = s.getCustomerName() + " • KES " + s.getAmountPaidKes() +
                                    " • " + (s.paymentMethod != null ? s.paymentMethod : "Cash");
                            rows.add(row);
                        }
                        ((com.example.sbms.adapter.SimpleListAdapter) rvRecent.getAdapter()).setItems(rows);
                    }
                }
            }

            @Override
            public void onFailure(Call<java.util.List<com.example.sbms.model.SaleRecord>> call, Throwable t) {
                tvSalesAmount.setText("KES 0.00");
            }
        });

        // Compute total inventory count
        new Thread(() -> {
            try {
                retrofit2.Response<java.util.List<com.example.sbms.model.Product>> resp =
                        apiService.getAllProducts(businessId).execute();
                int totalStock = 0;
                if (resp.isSuccessful() && resp.body() != null) {
                    for (com.example.sbms.model.Product p : resp.body()) {
                        if (p.getStock() != null) totalStock += p.getStock();
                    }
                }
                int finalTotalStock = totalStock;
                runOnUiThread(() -> tvInventoryCount.setText(String.valueOf(finalTotalStock)));
            } catch (Exception ignored) {
                runOnUiThread(() -> tvInventoryCount.setText("0"));
            }
        }).start();

        // Use correct method name getForBusinessOnDay()
        com.example.sbms.data.ExpensesRepository expRepo = new com.example.sbms.data.ExpensesRepository(this);
        java.util.List<com.example.sbms.model.ExpenseRecord> todaysExp = expRepo.getForBusinessOnDay(businessId, start, end);
        java.math.BigDecimal expSum = java.math.BigDecimal.ZERO;
        for (com.example.sbms.model.ExpenseRecord e : todaysExp) {
            try {
                expSum = expSum.add(new java.math.BigDecimal(e.amountKes));
            } catch (Exception ignored) {}
        }
        tvExpensesAmount.setText("KES " + expSum.toPlainString());

        // Load employee count
        loadEmployeeCount();

        // Update Low Stock list
        new Thread(() -> {
            try {
                retrofit2.Response<java.util.List<com.example.sbms.model.Product>> resp =
                        apiService.getAllProducts(businessId).execute();
                java.util.List<String> lowRows = new java.util.ArrayList<>();
                if (resp.isSuccessful() && resp.body() != null) {
                    for (com.example.sbms.model.Product p : resp.body()) {
                        Integer stock = p.getStock();
                        Integer low = p.getLowStockPoint();
                        if (stock != null && low != null && stock <= low) {
                            lowRows.add(p.getName() + " • Stock: " + stock);
                        }
                    }
                }
                runOnUiThread(() -> {
                    androidx.recyclerview.widget.RecyclerView rvLow = findViewById(R.id.rvLowStockItems);
                    if (rvLow != null && rvLow.getAdapter() instanceof com.example.sbms.adapter.SimpleListAdapter) {
                        ((com.example.sbms.adapter.SimpleListAdapter) rvLow.getAdapter()).setItems(lowRows);
                    }
                });
            } catch (Exception ignored) {}
        }).start();
    }

    /**
     * Load monthly cashflow from API
     */
    private void loadMonthlyCashflow() {
        if (businessId == -1L) return;

        apiService.getMonthlyCashflow(businessId).enqueue(new Callback<Cashflow>() {
            @Override
            public void onResponse(Call<Cashflow> call, Response<Cashflow> response) {
                if (response.isSuccessful() && response.body() != null) {
                    Cashflow cashflow = response.body();
                    updateCashflowCard(cashflow);
                }
            }

            @Override
            public void onFailure(Call<Cashflow> call, Throwable t) {
                runOnUiThread(() -> {
                    if (tvCashFlowAmount != null) {
                        tvCashFlowAmount.setText("KES 0.00");
                    }
                });
            }
        });
    }

    /**
     * Update cashflow card with data
     */
    private void updateCashflowCard(Cashflow cashflow) {
        if (tvCashFlowAmount == null) return;

        double amount = cashflow.getCashflow() != null ? cashflow.getCashflow() : 0.0;
        String formattedAmount = String.format("KES %.2f", Math.abs(amount));

        tvCashFlowAmount.setText(formattedAmount);

        // Set color based on positive/negative
        if (cashflow.getIsPositive() != null && cashflow.getIsPositive()) {
            tvCashFlowAmount.setTextColor(getResources().getColor(R.color.green));
        } else {
            tvCashFlowAmount.setTextColor(getResources().getColor(R.color.red));
        }
    }

    private void loadEmployeeCount() {
        if (tvEmployeesCount == null || tvActiveEmployeesLabel == null) return;

        new Thread(() -> {
            try {
                retrofit2.Response<java.util.List<com.example.sbms.model.Employee>> resp =
                        apiService.getAllEmployees(businessId).execute();

                if (resp.isSuccessful() && resp.body() != null) {
                    int totalCount = resp.body().size();
                    int activeCount = 0;

                    for (com.example.sbms.model.Employee emp : resp.body()) {
                        if ("Active".equals(emp.getStatus())) {
                            activeCount++;
                        }
                    }

                    int finalActiveCount = activeCount;
                    runOnUiThread(() -> {
                        tvEmployeesCount.setText(String.valueOf(totalCount));
                        tvActiveEmployeesLabel.setText("Active: " + finalActiveCount);
                    });
                }
            } catch (Exception ignored) {
                runOnUiThread(() -> {
                    tvEmployeesCount.setText("0");
                    tvActiveEmployeesLabel.setText("Active: 0");
                });
            }
        }).start();
    }

    private void showHomeTab() {
        loadDashboardData();
        loadMonthlyCashflow();
    }

    private void showSalesTab() {
        Intent intent = new Intent(this, com.example.sbms.activity.SalesActivity.class);
        startActivity(intent);
    }

    private void showInventoryTab() {
        Intent intent = new Intent(this, com.example.sbms.activity.InventoryActivity.class);
        intent.putExtra("business_id", businessId);
        startActivity(intent);
    }

    private void showReportsTab() {
        Intent intent = new Intent(this, com.example.sbms.activity.ReportsActivity.class);
        intent.putExtra("business_id", businessId);
        startActivity(intent);
    }


    @Override
    public boolean onNavigationItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();

        if (id == R.id.nav_products) {
            Intent intent = new Intent(this, com.example.sbms.activity.ProductListActivity.class);
            intent.putExtra("business_id", businessId);
            startActivity(intent);
        } else if (id == R.id.nav_inventory) {
            Intent intent = new Intent(this, com.example.sbms.activity.InventoryActivity.class);
            intent.putExtra("business_id", businessId);
            startActivity(intent);
        } else if (id == R.id.nav_employees) {
            Intent intent = new Intent(this, com.example.sbms.activity.EmployeesActivity.class);
            intent.putExtra("business_id", businessId);
            startActivity(intent);
        } else if (id == R.id.nav_notifications) {
            Intent intent = new Intent(this, com.example.sbms.activity.NotificationsActivity.class);
            startActivity(intent);
        } else if (id == R.id.nav_sales) {
            Intent intent = new Intent(this, com.example.sbms.activity.SalesActivity.class);
            startActivity(intent);
        } else if (id == R.id.nav_reports) {
            Intent intent = new Intent(this, com.example.sbms.activity.ReportsActivity.class);
            intent.putExtra("business_id", businessId);
            startActivity(intent);
        } else if (id == R.id.nav_subshop_login) {
            Intent intent = new Intent(this, com.example.sbms.activity.SubshopLoginActivity.class);
            intent.putExtra("business_id", businessId);
            startActivity(intent);
        } else if (id == R.id.nav_payments) {
            Intent intent = new Intent(this, PaymentsActivity.class);
            intent.putExtra("business_id", businessId);
            startActivity(intent);
        } else if (id == R.id.nav_expenses) {
            Intent intent = new Intent(this, ExpensesActivity.class);
            intent.putExtra("business_id", businessId);
            startActivity(intent);
        } else if (id == R.id.nav_settings) {
            Intent intent = new Intent(this, SettingsActivity.class);
            intent.putExtra("business_id", businessId);
            startActivity(intent);
        } else if (id == R.id.nav_logout) {
            // Use PreferencesManager to clear data
            prefsManager.clearAll();

            Toast.makeText(this, "Logging out...", Toast.LENGTH_SHORT).show();

            // Navigate to MainActivity
            Intent intent = new Intent(this, MainActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
        }

        if (drawerLayout != null) {
            drawerLayout.closeDrawer(GravityCompat.START);
        }
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            if (drawerLayout != null) {
                if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
                    drawerLayout.closeDrawer(GravityCompat.START);
                } else {
                    drawerLayout.openDrawer(GravityCompat.START);
                }
            }
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}