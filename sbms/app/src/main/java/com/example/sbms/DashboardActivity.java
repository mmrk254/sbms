package com.example.sbms;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.MenuItem;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.example.sbms.api.ApiClient;
import com.example.sbms.api.ApiService;
import com.example.sbms.model.Cashflow;
import com.example.sbms.model.CustomerOrder;
import com.example.sbms.model.Employee;
import com.example.sbms.model.SaleRecord;
import com.example.sbms.model.SubshopMessage;
import com.example.sbms.utils.LanguageHelper;
import com.example.sbms.utils.PreferencesManager;
import com.example.sbms.utils.TimestampParser;
import com.example.sbms.utils.ThemeHelper;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.navigation.NavigationView;
import com.google.android.material.tabs.TabLayout;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class DashboardActivity extends AppCompatActivity implements NavigationView.OnNavigationItemSelectedListener {

    // Gallery pick request code for business logo
    private static final int PICK_LOGO_REQUEST = 100;

    private DrawerLayout drawerLayout;
    private NavigationView navigationView;
    private Toolbar toolbar;
    private BottomNavigationView bottomNav;
    private FloatingActionButton fabChatbot;
    private SwipeRefreshLayout swipeRefresh;

    // Dashboard Cards
    private MaterialCardView cardSales, cardInventory, cardProfit, cardExpenses, cardEmployees, cardSalesOverview;
    private TextView tvSalesAmount, tvInventoryCount, tvProfitAmount, tvExpensesAmount;
    private TextView tvEmployeesCount, tvActiveEmployeesLabel;
    private TextView tvWelcomeMessage, tvUserRole;

    // Sales Chart
    private ChipGroup chipTimeRange;
    private TabLayout tabLayout;
    private com.example.sbms.view.SalesChartView salesChartView;
    private int selectedChartTab = 0; // Sales only in overview

    // Notification badge on the drawer nav item
    private TextView tvNotificationBadge;
    private android.view.View notificationBadge;

    // Nav drawer header views (populated in setupNavHeader)
    private ImageView navHeaderLogo;
    private TextView navHeaderBusinessName;
    private TextView navHeaderEmail;

    private PreferencesManager prefsManager;
    private ApiService apiService;
    private boolean isAdminUser = true;
    private String userName;
    private String businessName;
    private String userEmail;
    private long businessId = -1L;

    // Data holders for calculations
    private double totalSales = 0.0;
    private double totalExpenses = 0.0;
    private final List<CustomerOrder> allOrdersCache = new ArrayList<>();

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
        setupNavHeader();   // ← binds real name/email/logo into drawer header
        setupDashboard();
        setupBackPressed();
        ensureNotificationPermission();

        // Load all dashboard data
        loadDashboardData();
    }

    private void ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 4401);
        }
    }

    // ═══════════════════════════════════════════════════════════════
    //  USER DATA
    // ═══════════════════════════════════════════════════════════════

    private void getUserData() {
        // First try to get data from Intent (from login/register)
        Intent intent = getIntent();
        businessName = intent.getStringExtra("business_name");
        userName     = intent.getStringExtra("owner_name");
        userEmail    = intent.getStringExtra("email");
        businessId   = intent.getLongExtra("business_id", -1L);

        // If not available from Intent, try PreferencesManager
        if (businessName == null || userName == null || businessId == -1L) {
            businessName = prefsManager.getBusinessName();
            userName     = prefsManager.getOwnerName();
            userEmail    = "";
            businessId   = prefsManager.getBusinessId();
        } else {
            // Save to PreferencesManager for future use
            prefsManager.setBusinessId(businessId);
            prefsManager.setBusinessName(businessName);
            prefsManager.setOwnerName(userName);
        }

        // Extract first name from full name for dashboard display
        String[] nameParts = userName != null ? userName.split(" ") : new String[]{"User"};
        String firstName = nameParts.length > 0 ? nameParts[0] : userName;

        // Update business name to show as "BusinessName Dashboard"
        if (businessName != null && !businessName.isEmpty()) {
            if (!businessName.toLowerCase().contains("dashboard")) {
                businessName = businessName + " Dashboard";
            }
        } else {
            businessName = firstName + " Tech Business Dashboard";
        }
    }

    // ═══════════════════════════════════════════════════════════════
    //  INIT VIEWS
    // ═══════════════════════════════════════════════════════════════

    private void initViews() {
        try {
            drawerLayout   = findViewById(R.id.drawerLayout);
            navigationView = findViewById(R.id.navigationView);
            toolbar        = findViewById(R.id.toolbar);
            bottomNav      = findViewById(R.id.bottomNav);
            fabChatbot     = findViewById(R.id.fabChatbot);
            swipeRefresh   = findViewById(R.id.swipeDashboard);

            // Dashboard Cards
            cardSales      = findViewById(R.id.cardSales);
            cardInventory  = findViewById(R.id.cardInventory);
            cardProfit     = findViewById(R.id.cardProfit);
            cardExpenses   = findViewById(R.id.cardExpenses);
            cardEmployees  = findViewById(R.id.cardEmployees);
            cardSalesOverview = findViewById(R.id.cardSalesOverview);

            // Card TextViews
            tvSalesAmount         = findViewById(R.id.tvSalesAmount);
            tvInventoryCount      = findViewById(R.id.tvInventoryCount);
            tvProfitAmount        = findViewById(R.id.tvProfitAmount);
            tvExpensesAmount      = findViewById(R.id.tvExpensesAmount);
            tvEmployeesCount      = findViewById(R.id.tvEmployeesCount);
            tvActiveEmployeesLabel = findViewById(R.id.tvActiveEmployeesLabel);

            // Welcome section
            tvWelcomeMessage = findViewById(R.id.tvWelcomeMessage);
            tvUserRole       = findViewById(R.id.tvUserRole);

            // Sales Chart
            chipTimeRange  = findViewById(R.id.chipTimeRange);
            tabLayout      = findViewById(R.id.tabLayout);
            salesChartView = findViewById(R.id.salesChartView);

            android.util.Log.d("DashboardActivity", "All views initialized successfully");

            // Notification badge on the nav drawer Notifications item
            notificationBadge   = navigationView != null
                    ? navigationView.findViewById(R.id.tvNavNotificationBadge) : null;
            tvNotificationBadge = navigationView != null
                    ? (TextView) navigationView.findViewById(R.id.tvNavNotificationBadge) : null;

            // Setup RecyclerViews: recent transactions and low stock
            androidx.recyclerview.widget.RecyclerView rvRecent = findViewById(R.id.rvRecentTransactions);
            androidx.recyclerview.widget.RecyclerView rvLow    = findViewById(R.id.rvLowStockItems);
            if (rvRecent != null) {
                rvRecent.setLayoutManager(new androidx.recyclerview.widget.LinearLayoutManager(this));
                rvRecent.setAdapter(new com.example.sbms.adapter.SimpleListAdapter());
            }
            if (rvLow != null) {
                rvLow.setLayoutManager(new androidx.recyclerview.widget.LinearLayoutManager(this));
                rvLow.setAdapter(new com.example.sbms.adapter.SimpleListAdapter());
            }
        } catch (Exception e) {
            android.util.Log.e("DashboardActivity", "Error in initViews: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // ═══════════════════════════════════════════════════════════════
    //  TOOLBAR
    // ═══════════════════════════════════════════════════════════════

    private void setupToolbar() {
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(businessName);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
    }

    // ═══════════════════════════════════════════════════════════════
    //  NAV HEADER — real business name, email, and logo picker
    // ═══════════════════════════════════════════════════════════════

    private void setupNavHeader() {
        if (navigationView == null) return;

        android.view.View headerView = navigationView.getHeaderView(0);
        if (headerView == null) return;

        navHeaderBusinessName = headerView.findViewById(R.id.navHeaderBusinessName);
        navHeaderEmail        = headerView.findViewById(R.id.navHeaderEmail);
        navHeaderLogo         = headerView.findViewById(R.id.navHeaderLogo);

        // Display real business name (strip "Dashboard" suffix for the drawer)
        String displayName = prefsManager.getBusinessName();
        if (displayName == null || displayName.isEmpty()) displayName = businessName;
        if (displayName.endsWith(" Dashboard")) {
            displayName = displayName.substring(0, displayName.length() - 10);
        }
        if (navHeaderBusinessName != null) navHeaderBusinessName.setText(displayName);

        // Display email
        String email = (userEmail != null && !userEmail.isEmpty()) ? userEmail : "";
        if (navHeaderEmail != null) navHeaderEmail.setText(email);

        // Load previously saved logo from SharedPreferences
        loadNavLogo();
        if (navHeaderLogo != null) navHeaderLogo.setOnClickListener(v -> openLogoPicker());
        loadRemoteBusinessLogo();
    }

    private void openLogoPicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(intent, PICK_LOGO_REQUEST);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_LOGO_REQUEST && resultCode == RESULT_OK && data != null) {
            Uri logoUri = data.getData();
            if (logoUri != null) {
                try {
                    final int takeFlags = data.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION;
                    getContentResolver().takePersistableUriPermission(logoUri, takeFlags);
                } catch (Exception ignored) {
                }
                // Persist URI so it survives restarts
                prefsManager.setLogoUri(logoUri.toString());
                try {
                    String encoded = com.example.sbms.utils.BusinessLogoUtil.encodeImage(this, logoUri);
                    prefsManager.setBusinessLogoBase64(encoded);
                    Bitmap logo = com.example.sbms.utils.BusinessLogoUtil.decodeBitmap(encoded);
                    if (navHeaderLogo != null && logo != null) navHeaderLogo.setImageBitmap(logo);
                    java.util.Map<String, String> body = new java.util.HashMap<>();
                    body.put("contentType", "image/jpeg");
                    body.put("logoBase64", encoded);
                    apiService.saveBusinessLogo(businessId, body).enqueue(new Callback<java.util.Map<String, String>>() {
                        @Override public void onResponse(Call<java.util.Map<String, String>> call, Response<java.util.Map<String, String>> response) {
                            if (!response.isSuccessful()) Toast.makeText(DashboardActivity.this, "Logo is saved on this phone but could not be synced", Toast.LENGTH_LONG).show();
                        }
                        @Override public void onFailure(Call<java.util.Map<String, String>> call, Throwable error) {
                            Toast.makeText(DashboardActivity.this, "Logo is saved on this phone. Connect to sync it across devices.", Toast.LENGTH_LONG).show();
                        }
                    });
                } catch (Exception error) {
                    Toast.makeText(this, "Could not open that image. Choose a smaller JPG, PNG, or WebP logo.", Toast.LENGTH_LONG).show();
                }
            }
        }
    }

    /** Re-applies the saved logo whenever the activity resumes (e.g. returning from Settings). */
    @Override
    protected void onResume() {
        super.onResume();
        loadNavLogo();
        updateNotificationBadge();
        updateOrdersBadge();
    }

    /**
     * Reads the unread message count that subshop employees wrote via
     * SubshopDashboardActivity.sendMessageToOwner() and displays a badge
     * on the Notifications drawer item.
     *
     * The badge view must exist in your nav_header or navigation menu layout
     * with id="tvNavNotificationBadge".
     */
    private void updateNotificationBadge() {
        apiService.getMessageUnreadCount(businessId).enqueue(new Callback<Map<String, Long>>() {
            @Override
            public void onResponse(Call<Map<String, Long>> call, Response<Map<String, Long>> response) {
                SharedPreferences sp = getSharedPreferences("SBMSPreferences", android.content.Context.MODE_PRIVATE);
                long localUnread = sp.getInt("owner_unread_" + businessId, 0);
                long unread = localUnread;
                if (response.isSuccessful() && response.body() != null && response.body().get("unreadCount") != null) {
                    unread = Math.max(localUnread, response.body().get("unreadCount"));
                    if (unread == 0) {
                        refreshUnreadFromMessages();
                        return;
                    }
                } else {
                    unread = sp.getInt("owner_unread_" + businessId, 0);
                }
                applyUnreadBadge((int) unread);
            }

            @Override
            public void onFailure(Call<Map<String, Long>> call, Throwable t) {
                SharedPreferences sp = getSharedPreferences("SBMSPreferences", android.content.Context.MODE_PRIVATE);
                int unread = sp.getInt("owner_unread_" + businessId, 0);
                if (unread == 0) {
                    refreshUnreadFromMessages();
                } else {
                    applyUnreadBadge(unread);
                }
            }
        });
    }

    private void refreshUnreadFromMessages() {
        apiService.getBusinessMessages(businessId).enqueue(new Callback<List<SubshopMessage>>() {
            @Override
            public void onResponse(Call<List<SubshopMessage>> call, Response<List<SubshopMessage>> response) {
                int unread = 0;
                if (response.isSuccessful() && response.body() != null) {
                    for (SubshopMessage msg : response.body()) {
                        if (!msg.isReadByOwner() && !"OWNER".equalsIgnoreCase(msg.getSenderRole())) {
                            unread++;
                        }
                    }
                }
                applyUnreadBadge(unread);
            }

            @Override
            public void onFailure(Call<List<SubshopMessage>> call, Throwable t) {
                applyUnreadBadge(0);
            }
        });
    }

    private void applyUnreadBadge(int unread) {
        if (navigationView == null) return;
        android.view.View badgeView = navigationView.findViewById(R.id.tvNavNotificationBadge);
        if (badgeView instanceof TextView) {
            if (unread > 0) {
                badgeView.setVisibility(android.view.View.VISIBLE);
                ((TextView) badgeView).setText(unread > 99 ? "99+" : String.valueOf(unread));
            } else {
                badgeView.setVisibility(android.view.View.GONE);
            }
        }
    }

    private void loadNavLogo() {
        if (navHeaderLogo == null) return;
        String name = prefsManager.getBusinessName();
        if (name == null || name.trim().isEmpty()) name = businessName;
        String initials = getInitials(name);
        int start = prefsManager.getLogoColorStart();
        int end = prefsManager.getLogoColorEnd();
        Bitmap logo = com.example.sbms.utils.BusinessLogoUtil.decodeBitmap(prefsManager.getBusinessLogoBase64());
        navHeaderLogo.setImageBitmap(logo != null ? logo : buildInitialsBitmap(180, initials, start, end));
        navHeaderLogo.setPadding(0, 0, 0, 0);
        navHeaderLogo.clearColorFilter();
    }

    private void applyLogoToImageView(ImageView iv, Uri uri) {
        if (iv == null || uri == null) return;
        try { iv.setImageURI(uri); } catch (Exception ignored) { }
    }

    private void loadRemoteBusinessLogo() {
        if (businessId <= 0 || apiService == null) return;
        apiService.getBusinessLogo(businessId).enqueue(new Callback<java.util.Map<String, String>>() {
            @Override public void onResponse(Call<java.util.Map<String, String>> call, Response<java.util.Map<String, String>> response) {
                if (!response.isSuccessful() || response.body() == null) return;
                String encoded = response.body().get("logoBase64");
                if (encoded == null || encoded.isBlank()) return;
                prefsManager.setBusinessLogoBase64(encoded);
                Bitmap logo = com.example.sbms.utils.BusinessLogoUtil.decodeBitmap(encoded);
                if (logo != null && navHeaderLogo != null) navHeaderLogo.setImageBitmap(logo);
            }
            @Override public void onFailure(Call<java.util.Map<String, String>> call, Throwable error) { }
        });
    }

    private String getInitials(String name) {
        if (name == null || name.trim().isEmpty()) return "SB";
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 1) {
            String p = parts[0].toUpperCase(Locale.getDefault());
            return p.length() >= 2 ? p.substring(0, 2) : p;
        }
        String a = parts[0].substring(0, 1).toUpperCase(Locale.getDefault());
        String b = parts[1].substring(0, 1).toUpperCase(Locale.getDefault());
        return a + b;
    }

    private Bitmap buildInitialsBitmap(int sizePx, String initials, int startColor, int endColor) {
        Bitmap bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);

        Paint circlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        circlePaint.setShader(new LinearGradient(0, 0, sizePx, sizePx, startColor, endColor, Shader.TileMode.CLAMP));
        float r = sizePx / 2f;
        canvas.drawCircle(r, r, r, circlePaint);

        Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        textPaint.setColor(0xFFFFFFFF);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(sizePx * 0.38f);
        textPaint.setFakeBoldText(true);
        float y = r - ((textPaint.descent() + textPaint.ascent()) / 2f);
        canvas.drawText(initials, r, y, textPaint);
        return bmp;
    }

    // ═══════════════════════════════════════════════════════════════
    //  NAVIGATION (drawer toggle, bottom nav, FAB, swipe refresh)
    // ═══════════════════════════════════════════════════════════════

    private void setupNavigation() {
        // Drawer toggle
        if (drawerLayout != null && navigationView != null) {
            ActionBarDrawerToggle toggle = new ActionBarDrawerToggle(
                    this, drawerLayout, toolbar,
                    R.string.navigation_drawer_open,
                    R.string.navigation_drawer_close);
            drawerLayout.addDrawerListener(toggle);
            toggle.syncState();
            navigationView.setNavigationItemSelectedListener(this);
        }

        // Bottom navigation
        if (bottomNav != null) {
            bottomNav.setOnItemSelectedListener(item -> {
                int id = item.getItemId();
                if (id == R.id.nav_bottom_home) {
                    showHomeTab();
                    return true;
                } else if (id == R.id.nav_bottom_sales) {
                    showSalesTab();
                    return true;
                } else if (id == R.id.nav_bottom_inventory) {
                    showInventoryTab();
                    return true;
                } else if (id == R.id.nav_bottom_reports) {
                    showReportsTab();
                    return true;
                }
                return false;
            });
        }

        // FAB Chatbot
        if (fabChatbot != null) {
            fabChatbot.setOnClickListener(v -> {
                Intent intent = new Intent(this, ChatbotActivity.class);
                intent.putExtra("business_id", businessId);
                startActivity(intent);
            });
        }

        // Pull-to-refresh
        if (swipeRefresh != null) {
            swipeRefresh.setOnRefreshListener(() -> {
                loadDashboardData();
                // Stop refreshing after 1.5 seconds (enough time for API calls)
                swipeRefresh.postDelayed(() -> swipeRefresh.setRefreshing(false), 1500);
            });
        }
    }

    // ═══════════════════════════════════════════════════════════════
    //  DASHBOARD SETUP (welcome text, card listeners, chart chips)
    // ═══════════════════════════════════════════════════════════════

    private void setupDashboard() {
        // Welcome message
        if (tvWelcomeMessage != null) {
            String greeting = getGreeting();
            tvWelcomeMessage.setText(greeting + ", " + userName + "!");
        }

        if (tvUserRole != null) {
            tvUserRole.setText(isAdminUser ? "Admin" : "Manager");
        }

        // Card click listeners
        if (cardSales != null) {
            cardSales.setOnClickListener(v -> showSalesTab());
        }

        if (cardInventory != null) {
            cardInventory.setOnClickListener(v -> showInventoryTab());
        }

        if (cardExpenses != null) {
            cardExpenses.setOnClickListener(v -> {
                Intent intent = new Intent(this, ExpensesActivity.class);
                intent.putExtra("business_id", businessId);
                startActivity(intent);
            });
        }

        if (cardProfit != null) {
            cardProfit.setOnClickListener(v -> showReportsTab());
        }

        if (cardEmployees != null) {
            cardEmployees.setOnClickListener(v -> {
                Intent intent = new Intent(this, com.example.sbms.activity.EmployeesActivity.class);
                intent.putExtra("business_id", businessId);
                startActivity(intent);
            });
        }

        if (cardSalesOverview != null) {
            cardSalesOverview.setOnClickListener(v -> {
                showSalesTab();
            });
        }


        // Setup chart time range chips
        if (chipTimeRange != null) {
            chipTimeRange.setOnCheckedStateChangeListener((group, checkedIds) -> {
                if (!checkedIds.isEmpty()) {
                    int checkedId = checkedIds.get(0);
                    Chip chip = findViewById(checkedId);
                    if (chip != null) {
                        String period = chip.getText().toString();
                        loadSalesChart(period);
                    }
                }
            });

            // Load default (7 days)
            loadSalesChart("7 Days");
        }

        if (tabLayout != null) tabLayout.removeAllTabs();
    }

    private void setupBackPressed() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (drawerLayout != null && drawerLayout.isDrawerOpen(GravityCompat.START)) {
                    drawerLayout.closeDrawer(GravityCompat.START);
                } else {
                    finish();
                }
            }
        });
    }

    private String getGreeting() {
        Calendar calendar = Calendar.getInstance();
        int hour = calendar.get(Calendar.HOUR_OF_DAY);
        if (hour >= 0 && hour < 12) {
            return "Good Morning";
        } else if (hour >= 12 && hour < 17) {
            return "Good Afternoon";
        } else {
            return "Good Evening";
        }
    }

    // ═══════════════════════════════════════════════════════════════
    //  DATA LOADING
    // ═══════════════════════════════════════════════════════════════

    /**
     * Load all dashboard data
     */
    private void loadDashboardData() {
        if (businessId == -1L) {
            Toast.makeText(this, "Error: Business ID not found", Toast.LENGTH_SHORT).show();
            return;
        }

        android.util.Log.d("DashboardActivity", "Loading dashboard data for business_id: " + businessId);

        loadTotalSales();
        loadTotalExpenses();
        loadInventoryCount();
        loadEmployeeCount();
        loadRecentTransactions();
        loadLowStockItems();
        loadOrdersBadgeOnly();
        String period = getSelectedPeriod();
        loadSalesChart(period);
    }

    private String getSelectedPeriod() {
        if (chipTimeRange == null) return "7 Days";
        int checkedId = chipTimeRange.getCheckedChipId();
        Chip chip = findViewById(checkedId);
        return chip != null ? chip.getText().toString() : "7 Days";
    }

    /**
     * Load total sales from API
     */
    private void loadTotalSales() {
        if (tvSalesAmount == null) return;

        apiService.getSalesForBusiness(businessId).enqueue(new Callback<List<SaleRecord>>() {
            @Override
            public void onResponse(Call<List<SaleRecord>> call, Response<List<SaleRecord>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    double total = 0.0;

                    for (SaleRecord sale : response.body()) {
                        try {
                            total += sale.getAmountPaidKes();
                        } catch (Exception e) {
                            e.printStackTrace();
                        }
                    }

                    totalSales = total;

                    runOnUiThread(() -> {
                        tvSalesAmount.setText(String.format("KES %.2f", totalSales));
                        calculateProfit();
                    });

                    android.util.Log.d("DashboardActivity", "Total Sales: " + totalSales);

                } else {
                    runOnUiThread(() -> tvSalesAmount.setText("KES 0.00"));
                }
            }

            @Override
            public void onFailure(Call<List<SaleRecord>> call, Throwable t) {
                android.util.Log.e("DashboardActivity", "Error loading sales: " + t.getMessage());
                runOnUiThread(() -> tvSalesAmount.setText("KES 0.00"));
            }
        });
    }

    /**
     * Load total expenses from API
     */
    private void loadTotalExpenses() {
        if (tvExpensesAmount == null) return;

        apiService.getTotalExpenses(businessId).enqueue(new Callback<Map<String, Double>>() {
            @Override
            public void onResponse(Call<Map<String, Double>> call, Response<Map<String, Double>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    Double expenses = response.body().get("totalExpenses");
                    totalExpenses = expenses != null ? expenses : 0.0;

                    runOnUiThread(() -> {
                        tvExpensesAmount.setText(String.format("KES %.2f", totalExpenses));
                        calculateProfit();
                    });

                    android.util.Log.d("DashboardActivity", "Total Expenses: " + totalExpenses);
                } else {
                    runOnUiThread(() -> tvExpensesAmount.setText("KES 0.00"));
                }
            }

            @Override
            public void onFailure(Call<Map<String, Double>> call, Throwable t) {
                android.util.Log.e("DashboardActivity", "Error loading expenses: " + t.getMessage());
                runOnUiThread(() -> tvExpensesAmount.setText("KES 0.00"));
            }
        });
    }

    /**
     * Calculate and display profit (Sales - Expenses)
     */
    private void calculateProfit() {
        if (tvProfitAmount == null) return;

        double profit = totalSales - totalExpenses;

        runOnUiThread(() -> {
            tvProfitAmount.setText(String.format("KES %.2f", Math.abs(profit)));

            // Set color based on profit/loss
            if (profit >= 0) {
                tvProfitAmount.setTextColor(getResources().getColor(android.R.color.holo_green_dark));
            } else {
                tvProfitAmount.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
            }
        });

        android.util.Log.d("DashboardActivity", "Profit calculated: " + profit);
    }

    /**
     * Load inventory count
     */
    private void loadInventoryCount() {
        if (tvInventoryCount == null) return;

        new Thread(() -> {
            try {
                retrofit2.Response<List<com.example.sbms.model.Product>> resp =
                        apiService.getAllProducts(businessId).execute();

                if (resp.isSuccessful() && resp.body() != null) {
                    int totalProducts = resp.body().size();
                    int totalStock = 0;

                    for (com.example.sbms.model.Product product : resp.body()) {
                        Integer stock = product.getStock();
                        if (stock != null) {
                            totalStock += stock;
                        }
                    }

                    int finalTotalStock = totalStock;
                    runOnUiThread(() -> {
                        tvInventoryCount.setText(String.valueOf(finalTotalStock) + " items");
                    });

                    android.util.Log.d("DashboardActivity", "Inventory: " + totalProducts + " products, " + totalStock + " items");
                } else {
                    runOnUiThread(() -> tvInventoryCount.setText("0 items"));
                }
            } catch (Exception e) {
                android.util.Log.e("DashboardActivity", "Error loading inventory: " + e.getMessage());
                runOnUiThread(() -> tvInventoryCount.setText("0 items"));
            }
        }).start();
    }

    /**
     * Load employee count
     */
    private void loadEmployeeCount() {
        if (tvEmployeesCount == null || tvActiveEmployeesLabel == null) return;

        new Thread(() -> {
            try {
                retrofit2.Response<List<com.example.sbms.model.Employee>> resp =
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

                    android.util.Log.d("DashboardActivity", "Employees: " + totalCount + " total, " + activeCount + " active");
                }
            } catch (Exception e) {
                android.util.Log.e("DashboardActivity", "Error loading employees: " + e.getMessage());
                runOnUiThread(() -> {
                    tvEmployeesCount.setText("0");
                    tvActiveEmployeesLabel.setText("Active: 0");
                });
            }
        }).start();
    }

    /**
     * Load recent transactions
     */
    private void loadRecentTransactions() {
        new Thread(() -> {
            try {
                List<String> recentRows = new ArrayList<>();
                Response<List<SaleRecord>> resp =
                        apiService.getSalesForBusiness(businessId).execute();

                if (resp.isSuccessful() && resp.body() != null) {
                    List<SaleRecord> sales = resp.body();
                    sales.sort((s1, s2) -> Long.compare(s2.getTimestampMillis(), s1.getTimestampMillis()));
                    int count = Math.min(5, sales.size());
                    for (int i = 0; i < count; i++) {
                        SaleRecord sale = sales.get(i);
                        String date = formatDate(sale.getTimestampMillis());
                        recentRows.add(sale.getCustomerName() + " • KES " +
                                String.format("%.2f", sale.getAmountPaidKes()) + " • " + date);
                    }
                }

                runOnUiThread(() -> {
                    androidx.recyclerview.widget.RecyclerView rvRecent = findViewById(R.id.rvRecentTransactions);
                    if (rvRecent != null && rvRecent.getAdapter() instanceof com.example.sbms.adapter.SimpleListAdapter) {
                        ((com.example.sbms.adapter.SimpleListAdapter) rvRecent.getAdapter()).setItems(recentRows);
                    }
                });
            } catch (Exception e) {
                android.util.Log.e("DashboardActivity", "Error loading recent transactions: " + e.getMessage());
            }
        }).start();
    }

    /**
     * Load low stock items
     */
    private void loadLowStockItems() {
        new Thread(() -> {
            try {
                List<String> lowRows = new ArrayList<>();
                retrofit2.Response<List<com.example.sbms.model.Product>> resp =
                        apiService.getAllProducts(businessId).execute();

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
            } catch (Exception e) {
                android.util.Log.e("DashboardActivity", "Error loading low stock items: " + e.getMessage());
            }
        }).start();
    }

    /**
     * Load sales chart data based on time period
     */
    private void loadSalesChart(String period) {
        if (salesChartView == null) {
            android.util.Log.e("DashboardActivity", "salesChartView is null!");
            return;
        }

        android.util.Log.d("DashboardActivity", "Loading sales chart for period: " + period);

        new Thread(() -> {
            try {
                // Determine days based on period
                int days = 7;
                if (period.contains("30")) {
                    days = 30;
                } else if (period.contains("90")) {
                    days = 90;
                }

                // Get all sales
                Response<List<SaleRecord>> resp =
                        apiService.getSalesForBusiness(businessId).execute();

                if (resp.isSuccessful() && resp.body() != null) {
                    List<SaleRecord> allSales = resp.body();

                    long currentTime = System.currentTimeMillis();

                    // Create data points for chart
                    List<Float> salesData = new ArrayList<>();
                    List<String> labels = new ArrayList<>();

                    // Group sales by day
                    for (int i = days - 1; i >= 0; i--) {
                        long dayStart = currentTime - (i * 24L * 60L * 60L * 1000L);
                        long dayEnd = dayStart + (24L * 60L * 60L * 1000L);

                        double daySales = 0.0;
                        for (SaleRecord sale : allSales) {
                            long saleTime = sale.getTimestampMillis();
                            if (saleTime >= dayStart && saleTime < dayEnd) {
                                daySales += sale.getAmountPaidKes();
                            }
                        }

                        salesData.add((float) daySales);

                        // Create label (e.g., "Mon", "Tue", or "Jan 1", "Jan 2")
                        Calendar cal = Calendar.getInstance();
                        cal.setTimeInMillis(dayStart);
                        if (days <= 7) {
                            labels.add(new SimpleDateFormat("EEE", Locale.getDefault()).format(cal.getTime()));
                        } else {
                            labels.add(new SimpleDateFormat("MMM d", Locale.getDefault()).format(cal.getTime()));
                        }
                    }

                    android.util.Log.d("DashboardActivity", "Chart data points: " + salesData.size());
                    android.util.Log.d("DashboardActivity", "Chart labels: " + labels);

                    // Update chart on UI thread
                    runOnUiThread(() -> {
                        try {
                            salesChartView.setData(salesData, labels);
                            salesChartView.invalidate();
                            android.util.Log.d("DashboardActivity", "Chart updated successfully");
                        } catch (Exception e) {
                            android.util.Log.e("DashboardActivity", "Error updating chart: " + e.getMessage());
                            e.printStackTrace();
                        }
                    });
                } else {
                    android.util.Log.e("DashboardActivity", "Failed to load sales data for chart");
                }
            } catch (Exception e) {
                android.util.Log.e("DashboardActivity", "Error loading sales chart: " + e.getMessage());
                e.printStackTrace();
            }
        }).start();
    }

    private void loadOrdersChart(String period) {
        if (salesChartView == null) return;

        new Thread(() -> {
            try {
                int days = 7;
                if (period.contains("30")) {
                    days = 30;
                } else if (period.contains("90")) {
                    days = 90;
                }

                Response<List<CustomerOrder>> resp = apiService.getCustomerOrdersForBusiness(businessId).execute();
                if (resp.isSuccessful() && resp.body() != null) {
                    List<CustomerOrder> allOrders = resp.body();
                    long currentTime = System.currentTimeMillis();

                    List<Float> orderData = new ArrayList<>();
                    List<String> labels = new ArrayList<>();

                    for (int i = days - 1; i >= 0; i--) {
                        long dayStart = currentTime - (i * 24L * 60L * 60L * 1000L);
                        long dayEnd = dayStart + (24L * 60L * 60L * 1000L);

                        int dayOrders = 0;
                        for (CustomerOrder order : allOrders) {
                            long ts = parseOrderTimestamp(order.getCreatedAt());
                            if (ts >= dayStart && ts < dayEnd) {
                                dayOrders++;
                            }
                        }
                        orderData.add((float) dayOrders);

                        Calendar cal = Calendar.getInstance();
                        cal.setTimeInMillis(dayStart);
                        if (days <= 7) {
                            labels.add(new SimpleDateFormat("EEE", Locale.getDefault()).format(cal.getTime()));
                        } else {
                            labels.add(new SimpleDateFormat("MMM d", Locale.getDefault()).format(cal.getTime()));
                        }
                    }

                    runOnUiThread(() -> {
                        salesChartView.setData(orderData, labels);
                        salesChartView.invalidate();
                    });
                }
            } catch (Exception e) {
                android.util.Log.e("DashboardActivity", "Error loading orders chart: " + e.getMessage());
            }
        }).start();
    }

    private long parseOrderTimestamp(String createdAt) {
        return TimestampParser.parseToMillis(createdAt);
    }

    /**
     * Format timestamp to readable date
     */
    private String formatDate(long timestamp) {
        SimpleDateFormat sdf = new SimpleDateFormat("MMM dd", Locale.getDefault());
        return sdf.format(new Date(timestamp));
    }

    private void loadOrdersBadgeOnly() {
        apiService.getCustomerOrdersForBusiness(businessId).enqueue(new Callback<List<CustomerOrder>>() {
            @Override
            public void onResponse(Call<List<CustomerOrder>> call, Response<List<CustomerOrder>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    allOrdersCache.clear();
                    allOrdersCache.addAll(response.body());
                    updateOrdersBadge();
                }
            }

            @Override
            public void onFailure(Call<List<CustomerOrder>> call, Throwable t) {
            }
        });
    }

    private void updateOrdersBadge() {
        if (navigationView == null) return;
        android.view.MenuItem item = navigationView.getMenu().findItem(R.id.nav_orders);
        if (item == null) {
            item = navigationView.getMenu().findItem(R.id.nav_customer_orders);
        }
        if (item == null) return;
        long lastSeen = getSharedPreferences("SBMSPreferences", MODE_PRIVATE)
                .getLong("orders_seen_" + businessId, 0L);
        int unseen = 0;
        for (CustomerOrder order : allOrdersCache) {
            long ts = parseOrderTimestamp(order.getCreatedAt());
            if (ts > lastSeen) unseen++;
        }
        item.setTitle(unseen > 0 ? "Customer Orders (" + unseen + ")" : "Customer Orders");
    }

    private void markOrdersAsSeen() {
        long now = System.currentTimeMillis();
        getSharedPreferences("SBMSPreferences", MODE_PRIVATE)
                .edit().putLong("orders_seen_" + businessId, now).apply();
        updateOrdersBadge();
    }

    private String safe(String s) {
        return s == null ? "" : s;
    }

    // ═══════════════════════════════════════════════════════════════
    //  TAB HELPERS
    // ═══════════════════════════════════════════════════════════════

    private void showHomeTab() {
        loadDashboardData();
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

    // ═══════════════════════════════════════════════════════════════
    //  DRAWER NAV ITEM SELECTED
    // ═══════════════════════════════════════════════════════════════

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
            // Clear unread count when opening notifications
            getSharedPreferences("SBMSPreferences", Context.MODE_PRIVATE)
                    .edit().putInt("owner_unread_" + businessId, 0).apply();
            updateNotificationBadge();
            Intent intent = new Intent(this, com.example.sbms.activity.NotificationsActivity.class);
            startActivity(intent);
        } else if (id == R.id.nav_sales) {
            Intent intent = new Intent(this, com.example.sbms.activity.SalesActivity.class);
            startActivity(intent);
        } else if (id == R.id.nav_reports) {
            Intent intent = new Intent(this, com.example.sbms.activity.ReportsActivity.class);
            intent.putExtra("business_id", businessId);
            startActivity(intent);
        } else if (id == R.id.nav_subshop_hub) {
            Intent intent = new Intent(this, com.example.sbms.activity.SubshopHubActivity.class);
            intent.putExtra("business_id", businessId);
            startActivity(intent);
        } else if (id == R.id.nav_payments) {
            Intent intent = new Intent(this, PaymentsActivity.class);
            intent.putExtra("business_id", businessId);
            startActivity(intent);
        } else if (id == R.id.nav_orders || id == R.id.nav_customer_orders) {
            markOrdersAsSeen();
            Intent intent = new Intent(this, com.example.sbms.activity.OrdersMenuActivity.class);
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
            String themeToKeep = prefsManager.getTheme();
            String languageToKeep = prefsManager.getLanguage();
            prefsManager.clearAll();
            if (themeToKeep != null) prefsManager.setTheme(themeToKeep);
            if (languageToKeep != null) prefsManager.setLanguage(languageToKeep);
            Toast.makeText(this, "Logging out...", Toast.LENGTH_SHORT).show();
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

    private void showMessageSubshopDialog() {
        apiService.getAllEmployees(businessId).enqueue(new Callback<List<Employee>>() {
            @Override
            public void onResponse(Call<List<Employee>> call, Response<List<Employee>> response) {
                if (!response.isSuccessful() || response.body() == null || response.body().isEmpty()) {
                    Toast.makeText(DashboardActivity.this, "No subshops found", Toast.LENGTH_SHORT).show();
                    return;
                }
                List<Employee> employees = response.body();
                String[] names = new String[employees.size()];
                for (int i = 0; i < employees.size(); i++) names[i] = employees.get(i).getFullName();
                final int[] selected = {0};
                new androidx.appcompat.app.AlertDialog.Builder(DashboardActivity.this)
                        .setTitle("Select Subshop")
                        .setSingleChoiceItems(names, 0, (d, which) -> selected[0] = which)
                        .setPositiveButton("Next", (d, w) -> showComposeMessageDialog(employees.get(selected[0])))
                        .setNegativeButton("Cancel", null)
                        .show();
            }

            @Override
            public void onFailure(Call<List<Employee>> call, Throwable t) {
                Toast.makeText(DashboardActivity.this, "Failed to load subshops", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showComposeMessageDialog(Employee employee) {
        EditText input = new EditText(this);
        input.setHint("Type message");
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Message " + employee.getFullName())
                .setView(input)
                .setPositiveButton("Send", (d, w) -> {
                    String text = input.getText() != null ? input.getText().toString().trim() : "";
                    if (text.isEmpty()) {
                        Toast.makeText(this, "Message cannot be empty", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    SubshopMessage message = new SubshopMessage();
                    message.setBusinessId(businessId);
                    message.setEmployeeId(employee.getId());
                    message.setSenderName("Owner");
                    message.setSenderRole("OWNER");
                    message.setMessageType("TEXT");
                    message.setMessageText(text);
                    apiService.sendSubshopMessage(message).enqueue(new Callback<SubshopMessage>() {
                        @Override
                        public void onResponse(Call<SubshopMessage> call, Response<SubshopMessage> response) {
                            Toast.makeText(DashboardActivity.this, response.isSuccessful() ? "Message sent" : "Failed to send", Toast.LENGTH_SHORT).show();
                        }

                        @Override
                        public void onFailure(Call<SubshopMessage> call, Throwable t) {
                            Toast.makeText(DashboardActivity.this, "Network error sending message", Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
