package com.example.sbms.activity;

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

import com.example.sbms.R;
import com.example.sbms.api.ApiClient;
import com.example.sbms.api.ApiService;
import com.example.sbms.model.SaleRecord;
import com.example.sbms.model.Product;
import com.example.sbms.utils.LanguageHelper;
import com.example.sbms.utils.PreferencesManager;
import com.example.sbms.utils.ThemeHelper;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.navigation.NavigationView;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class SubshopDashboardActivity extends AppCompatActivity implements NavigationView.OnNavigationItemSelectedListener {

    private DrawerLayout drawerLayout;
    private NavigationView navigationView;
    private Toolbar toolbar;
    private BottomNavigationView bottomNav;
    private FloatingActionButton fabChatbot;

    private MaterialCardView cardSales, cardInventory, cardNotifications;
    private TextView tvSalesAmount, tvTotalSales, tvInventoryCount, tvNotificationsCount;
    private TextView tvWelcomeMessage, tvEmployeeRole;

    private PreferencesManager prefsManager;
    private ApiService apiService;
    private long businessId = -1L;
    private long employeeId = -1L;
    private String employeeName;
    private String employeeEmail;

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
        setContentView(R.layout.activity_subshop_dashboard);

        apiService = ApiClient.getRetrofitInstance().create(ApiService.class);

        // Get data from Intent
        Intent intent = getIntent();
        businessId = intent.getLongExtra("business_id", prefsManager.getBusinessId());
        employeeId = intent.getLongExtra("employee_id", -1L);
        employeeName = intent.getStringExtra("employee_name");
        employeeEmail = intent.getStringExtra("employee_email");

        initViews();
        setupToolbar();
        setupNavigation();
        setupBackPressedHandler();
        loadDashboardData();
    }

    private void initViews() {
        drawerLayout = findViewById(R.id.drawerLayout);
        navigationView = findViewById(R.id.navigationView);
        toolbar = findViewById(R.id.toolbar);
        bottomNav = findViewById(R.id.bottomNav);
        fabChatbot = findViewById(R.id.fabChatbot);

        cardSales = findViewById(R.id.cardSales);
        cardInventory = findViewById(R.id.cardInventory);
        cardNotifications = findViewById(R.id.cardNotifications);

        tvSalesAmount = findViewById(R.id.tvSalesAmount);
        tvTotalSales = findViewById(R.id.tvTotalSales);
        tvInventoryCount = findViewById(R.id.tvInventoryCount);
        tvNotificationsCount = findViewById(R.id.tvNotificationsCount);
        tvWelcomeMessage = findViewById(R.id.tvWelcomeMessage);
        tvEmployeeRole = findViewById(R.id.tvEmployeeRole);

        // Set welcome message
        String firstName = employeeName != null ? employeeName.split(" ")[0] : "Employee";
        tvWelcomeMessage.setText("Welcome, " + firstName + "!");
        tvEmployeeRole.setText("Subshop Manager");
    }

    private void setupToolbar() {
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Subshop Dashboard");
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
    }

    private void setupNavigation() {
        ActionBarDrawerToggle toggle = new ActionBarDrawerToggle(
                this, drawerLayout, toolbar, R.string.navigation_drawer_open, R.string.navigation_drawer_close);
        drawerLayout.addDrawerListener(toggle);
        toggle.syncState();

        navigationView.setNavigationItemSelectedListener(this);

        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_home) {
                loadDashboardData();
            } else if (id == R.id.nav_sales) {
                openSales();
            } else if (id == R.id.nav_inventory) {
                openInventory();
            } else if (id == R.id.nav_reports) {
                openReports();
            }
            return true;
        });

        fabChatbot.setOnClickListener(v -> {
            Intent intent = new Intent(v.getContext(), com.example.sbms.ChatbotActivity.class);
            v.getContext().startActivity(intent);
        });

        // Card click listeners
        cardSales.setOnClickListener(v -> openSales());
        cardInventory.setOnClickListener(v -> openInventory());
        cardNotifications.setOnClickListener(v -> openNotifications());
    }

    private void setupBackPressedHandler() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
                    drawerLayout.closeDrawer(GravityCompat.START);
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });
    }

    private void loadDashboardData() {
        loadTodaySales();
        loadInventoryCount();
        loadNotificationsCount();
    }

    private void loadTodaySales() {
        // Load today's sales for this business
        apiService.getTodaySales(businessId).enqueue(new Callback<List<SaleRecord>>() {
            @Override
            public void onResponse(Call<List<SaleRecord>> call, Response<List<SaleRecord>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    double totalAmount = 0;
                    int count = 0;

                    // Note: In production, filter by employeeId once you add that field to Sale
                    for (SaleRecord sale : response.body()) {
                        totalAmount += sale.getAmountPaidKes() != null ? sale.getAmountPaidKes() : 0;
                        count++;
                    }

                    tvSalesAmount.setText(String.format("KES %.2f", totalAmount));
                    tvTotalSales.setText(count + " sales");
                }
            }

            @Override
            public void onFailure(Call<List<SaleRecord>> call, Throwable t) {
                tvSalesAmount.setText("KES 0.00");
                tvTotalSales.setText("0 sales");
            }
        });
    }

    private void loadInventoryCount() {
        apiService.getAllProducts(businessId).enqueue(new Callback<List<Product>>() {
            @Override
            public void onResponse(Call<List<Product>> call, Response<List<Product>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    tvInventoryCount.setText(response.body().size() + " products");
                }
            }

            @Override
            public void onFailure(Call<List<Product>> call, Throwable t) {
                tvInventoryCount.setText("0 products");
            }
        });
    }

    private void loadNotificationsCount() {
        // For now, set a placeholder
        tvNotificationsCount.setText("5 new");
    }

    private void openSales() {
        Intent intent = new Intent(this, SalesActivity.class);
        intent.putExtra("business_id", businessId);
        intent.putExtra("employee_id", employeeId);
        intent.putExtra("subshop_mode", true);
        startActivity(intent);
    }

    private void openInventory() {
        Intent intent = new Intent(this, InventoryActivity.class);
        intent.putExtra("business_id", businessId);
        startActivity(intent);
    }

    private void openNotifications() {
        Intent intent = new Intent(this, NotificationsActivity.class);
        intent.putExtra("employee_id", employeeId);
        startActivity(intent);
    }

    private void openReports() {
        Intent intent = new Intent(this, ReportsActivity.class);
        intent.putExtra("business_id", businessId);
        intent.putExtra("employee_id", employeeId);
        intent.putExtra("subshop_mode", true);
        startActivity(intent);
    }

    @Override
    public boolean onNavigationItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();

        if (id == R.id.nav_inventory) {
            openInventory();
        } else if (id == R.id.nav_sales) {
            openSales();
        } else if (id == R.id.nav_notifications) {
            openNotifications();
        } else if (id == R.id.nav_reports) {
            openReports();
        } else if (id == R.id.nav_logout) {
            // Clear subshop session
            prefsManager.setSubshopMode(false);

            Toast.makeText(this, "Logging out...", Toast.LENGTH_SHORT).show();

            Intent intent = new Intent(this, SubshopLoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        }

        drawerLayout.closeDrawer(GravityCompat.START);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
                drawerLayout.closeDrawer(GravityCompat.START);
            } else {
                drawerLayout.openDrawer(GravityCompat.START);
            }
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}