package com.example.sbms.activity;

import android.Manifest;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.example.sbms.R;
import com.example.sbms.api.ApiClient;
import com.example.sbms.api.ApiService;
import com.example.sbms.model.SaleRecord;
import com.example.sbms.model.SubshopMessage;
import com.example.sbms.utils.LanguageHelper;
import com.example.sbms.utils.PreferencesManager;
import com.example.sbms.utils.ThemeHelper;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class SubshopDashboardActivity extends AppCompatActivity {

    private static final double COMMISSION_RATE = 0.03; // 3%

    private TextView tvEmployeeName, tvTodaySalesCount, tvTodaySalesAmount;
    private TextView tvTotalSalesAmount, tvCommissionEarned, tvCommissionNote;
    private MaterialCardView cardRecordSale, cardViewSales, cardViewReports, cardCommission, cardSendMessage;
    private BottomNavigationView bottomNav;
    private FloatingActionButton fabChatbot;
    private View notificationBadgeContainer;
    private TextView tvNotificationBadge;
    private SwipeRefreshLayout swipeRefreshLayout;

    private PreferencesManager prefsManager;
    private ApiService apiService;
    private long businessId;
    private long employeeId;
    private String employeeName;
    private String employeeEmail;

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
        setContentView(R.layout.activity_subshop_dashboard);

        // Get identity from intent or stored prefs
        employeeId    = getIntent().getLongExtra("employee_id", prefsManager.getSubshopEmployeeId());
        employeeName  = getIntent().getStringExtra("employee_name");
        employeeEmail = getIntent().getStringExtra("employee_email");
        businessId    = getIntent().getLongExtra("business_id", prefsManager.getBusinessId());

        if (employeeName == null) employeeName = prefsManager.getSubshopEmployeeName();
        if (employeeEmail == null) employeeEmail = prefsManager.getSubshopEmployeeEmail();

        // Persist session
        prefsManager.setSubshopMode(true);
        prefsManager.setSubshopEmployeeId(employeeId);
        prefsManager.setSubshopEmployeeName(employeeName);
        prefsManager.setSubshopEmployeeEmail(employeeEmail);

        apiService = ApiClient.getRetrofitInstance().create(ApiService.class);

        setupToolbar();
        initViews();
        setupClickListeners();
        ensureNotificationPermission();
        loadDashboardData();
    }

    private void ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 4402);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadDashboardData();
        updateNotificationBadge();
    }

    private void setupToolbar() {
        Toolbar toolbar = findViewById(R.id.toolbar);
        if (toolbar != null) {
            setSupportActionBar(toolbar);
            if (getSupportActionBar() != null) {
                getSupportActionBar().setTitle("Subshop");
                getSupportActionBar().setDisplayHomeAsUpEnabled(false);
            }
        }
    }

    private void initViews() {
        tvEmployeeName       = findViewById(R.id.tvEmployeeName);
        tvTodaySalesCount    = findViewById(R.id.tvTodaySalesCount);
        tvTodaySalesAmount   = findViewById(R.id.tvTodaySalesAmount);
        tvTotalSalesAmount   = findViewById(R.id.tvTotalSalesAmount);
        tvCommissionEarned   = findViewById(R.id.tvCommissionEarned);
        tvCommissionNote     = findViewById(R.id.tvCommissionNote);
        cardRecordSale       = findViewById(R.id.cardRecordSale);
        cardViewSales        = findViewById(R.id.cardViewSales);
        cardViewReports      = findViewById(R.id.cardViewReports);
        cardCommission       = findViewById(R.id.cardCommission);
        cardSendMessage      = findViewById(R.id.cardSendMessage);
        bottomNav            = findViewById(R.id.bottomNav);
        fabChatbot           = findViewById(R.id.fabChatbot);
        notificationBadgeContainer = findViewById(R.id.notificationBadgeContainer);
        tvNotificationBadge  = findViewById(R.id.tvNotificationBadge);
        swipeRefreshLayout = findViewById(R.id.swipeRefreshSubshop);

        if (tvEmployeeName != null) {
            tvEmployeeName.setText("Welcome, " + employeeName);
        }
        if (tvCommissionNote != null) {
            tvCommissionNote.setText(getString(R.string.commission_rate));
        }
    }

    private void setupClickListeners() {
        if (cardRecordSale != null) {
            cardRecordSale.setOnClickListener(v -> {
                Intent intent = new Intent(this, InventoryActivity.class);
                intent.putExtra("business_id", businessId);
                intent.putExtra("employee_id", employeeId);
                intent.putExtra("subshop_mode", true);
                startActivity(intent);
            });
        }

        if (cardViewSales != null) {
            cardViewSales.setOnClickListener(v -> {
                Intent intent = new Intent(this, SalesActivity.class);
                intent.putExtra("business_id", businessId);
                intent.putExtra("employee_id", employeeId);
                intent.putExtra("subshop_mode", true);
                intent.putExtra("filter_employee", true);
                startActivity(intent);
            });
        }

        if (cardViewReports != null) {
            cardViewReports.setOnClickListener(v -> {
                Intent intent = new Intent(this, ReportsActivity.class);
                intent.putExtra("business_id", businessId);
                intent.putExtra("employee_id", employeeId);
                intent.putExtra("subshop_mode", true);
                startActivity(intent);
            });
        }

        if (cardCommission != null) {
            cardCommission.setOnClickListener(v -> {
                Intent intent = new Intent(this, SubshopCommissionsActivity.class);
                intent.putExtra("business_id", businessId);
                intent.putExtra("employee_id", employeeId);
                startActivity(intent);
            });
        }

        if (cardSendMessage != null) {
            cardSendMessage.setOnClickListener(v -> openChat());
        }

        if (fabChatbot != null) {
            fabChatbot.setOnClickListener(v -> {
                Intent intent = new Intent(this, com.example.sbms.ChatbotActivity.class);
                intent.putExtra("business_id", businessId);
                intent.putExtra("employee_id", employeeId);
                intent.putExtra("subshop_mode", true);
                startActivity(intent);
            });
        }

        if (bottomNav != null) {
            bottomNav.setOnItemSelectedListener(item -> {
                int id = item.getItemId();
                if (id == R.id.nav_home) {
                    return true;
                } else if (id == R.id.nav_sales) {
                    Intent intent = new Intent(this, SalesActivity.class);
                    intent.putExtra("business_id", businessId);
                    intent.putExtra("employee_id", employeeId);
                    intent.putExtra("subshop_mode", true);
                    startActivity(intent);
                    return true;
                } else if (id == R.id.nav_inventory) {
                    Intent intent = new Intent(this, InventoryActivity.class);
                    intent.putExtra("business_id", businessId);
                    intent.putExtra("employee_id", employeeId);
                    intent.putExtra("subshop_mode", true);
                    startActivity(intent);
                    return true;
                } else if (id == R.id.nav_reports) {
                    Intent intent = new Intent(this, ReportsActivity.class);
                    intent.putExtra("business_id", businessId);
                    intent.putExtra("employee_id", employeeId);
                    intent.putExtra("subshop_mode", true);
                    startActivity(intent);
                    return true;
                }
                return false;
            });
        }

        if (swipeRefreshLayout != null) {
            swipeRefreshLayout.setOnRefreshListener(() -> {
                loadDashboardData();
                swipeRefreshLayout.postDelayed(() -> swipeRefreshLayout.setRefreshing(false), 1200);
            });
        }

        // Notification icon — subshop can view messages from owner if any
        if (notificationBadgeContainer != null) {
            notificationBadgeContainer.setOnClickListener(v -> {
                openNotificationsTarget();
            });
        }
    }

    // ─────────────────────────────────────────────────────────────
    //  Load data
    // ─────────────────────────────────────────────────────────────

    private void loadDashboardData() {
        if (businessId == -1L) {
            businessId = prefsManager.getBusinessId();
        }
        if (employeeId <= 0) {
            employeeId = prefsManager.getSubshopEmployeeId();
        }
        if (businessId == -1L) {
            setZeroStats();
            return;
        }

        apiService.getSalesForEmployee(businessId, employeeId).enqueue(new Callback<List<SaleRecord>>() {
            @Override
            public void onResponse(Call<List<SaleRecord>> call, Response<List<SaleRecord>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    List<SaleRecord> allSales = response.body();
                    if (allSales.isEmpty()) {
                        // Some saved sales may not carry employeeId in older records; retry using business scope.
                        loadSalesFallbackByBusiness();
                    } else {
                        displaySalesStats(allSales);
                    }
                } else {
                    loadSalesFallbackByBusiness();
                }
            }

            @Override
            public void onFailure(Call<List<SaleRecord>> call, Throwable t) {
                loadSalesFallbackByBusiness();
            }
        });
    }

    private void loadSalesFallbackByBusiness() {
        apiService.getSalesForBusiness(businessId).enqueue(new Callback<List<SaleRecord>>() {
            @Override
            public void onResponse(Call<List<SaleRecord>> call, Response<List<SaleRecord>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    List<SaleRecord> filtered = new ArrayList<>();
                    for (SaleRecord sale : response.body()) {
                        if (employeeId > 0 && sale.getEmployeeId() != null && sale.getEmployeeId().longValue() == employeeId) {
                            filtered.add(sale);
                        }
                    }
                    // Subshop dashboard must always be employee-specific.
                    displaySalesStats(filtered);
                } else {
                    setZeroStats();
                }
            }

            @Override
            public void onFailure(Call<List<SaleRecord>> call, Throwable t) {
                setZeroStats();
                Toast.makeText(SubshopDashboardActivity.this, getString(R.string.error_network), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void displaySalesStats(List<SaleRecord> sales) {
        // Today's window
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        long todayStart = cal.getTimeInMillis();

        int todayCount = 0;
        double todayAmount = 0.0;
        double totalAmount = 0.0;

        for (SaleRecord sale : sales) {
            double amount = sale.getAmountPaidKes() != null ? sale.getAmountPaidKes() : 0.0;
            totalAmount += amount;
            if (sale.getTimestampMillis() != null && sale.getTimestampMillis() >= todayStart) {
                todayCount++;
                todayAmount += amount;
            }
        }

        double commission = totalAmount * COMMISSION_RATE;

        if (tvTodaySalesCount  != null) tvTodaySalesCount.setText(String.valueOf(todayCount));
        if (tvTodaySalesAmount != null) tvTodaySalesAmount.setText(String.format("KES %.2f", todayAmount));
        if (tvTotalSalesAmount != null) tvTotalSalesAmount.setText(String.format("KES %.2f", totalAmount));
        if (tvCommissionEarned != null) tvCommissionEarned.setText(String.format("KES %.2f", commission));
    }

    private void setZeroStats() {
        if (tvTodaySalesCount  != null) tvTodaySalesCount.setText("0");
        if (tvTodaySalesAmount != null) tvTodaySalesAmount.setText("KES 0.00");
        if (tvTotalSalesAmount != null) tvTotalSalesAmount.setText("KES 0.00");
        if (tvCommissionEarned != null) tvCommissionEarned.setText("KES 0.00");
    }

    // ─────────────────────────────────────────────────────────────
    //  Commission withdraw dialog
    // ─────────────────────────────────────────────────────────────

    private void showWithdrawDialog() {
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.withdraw))
                .setMessage(getString(R.string.feature_coming_soon)
                        + "\n\n" + getString(R.string.withdraw_coming_soon))
                .setPositiveButton(getString(R.string.ok), null)
                .show();
    }

    // ─────────────────────────────────────────────────────────────
    //  Send message to main account
    // ─────────────────────────────────────────────────────────────

    private void showSendMessageDialog() {
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_send_message);
        dialog.setCancelable(true);

        EditText etMessage = dialog.findViewById(R.id.etMessage);
        Button btnSend     = dialog.findViewById(R.id.btnSend);
        Button btnCancel   = dialog.findViewById(R.id.btnCancel);

        if (btnCancel != null) btnCancel.setOnClickListener(v -> dialog.dismiss());

        if (btnSend != null) {
            btnSend.setOnClickListener(v -> {
                String text = etMessage != null ? etMessage.getText().toString().trim() : "";
                if (text.isEmpty()) {
                    if (etMessage != null) etMessage.setError(getString(R.string.error_required_field));
                    return;
                }
                sendMessageToOwner(text, dialog);
            });
        }

        dialog.show();
    }

    /**
     * Stores the message in SharedPreferences under a key the main account's
     * NotificationsActivity (or DashboardActivity) reads.
     *
     * Format: "subshop_msg_{businessId}_{timestamp}" → "senderName: message"
     * The main account reads all keys matching "subshop_msg_{businessId}_*".
     *
     * The message is sent through the authenticated /api/messages endpoint.
     * A local notification is retained only when the network request fails.
     */
    private void sendMessageToOwner(String text, Dialog dialog) {
        SubshopMessage payload = new SubshopMessage();
        payload.setBusinessId(businessId);
        payload.setEmployeeId(employeeId);
        payload.setSenderName(employeeName != null ? employeeName : "Subshop");
        payload.setSenderRole("SUBSHOP");
        payload.setMessageType("TEXT");
        payload.setMessageText(text);
        apiService.sendSubshopMessage(payload).enqueue(new Callback<SubshopMessage>() {
            @Override
            public void onResponse(Call<SubshopMessage> call, Response<SubshopMessage> response) {
                dialog.dismiss();
                if (response.isSuccessful()) {
                    Toast.makeText(SubshopDashboardActivity.this, getString(R.string.message_sent), Toast.LENGTH_SHORT).show();
                } else {
                    fallbackLocalMessage(text, dialog);
                }
            }

            @Override
            public void onFailure(Call<SubshopMessage> call, Throwable t) {
                fallbackLocalMessage(text, dialog);
            }
        });
    }

    private void fallbackLocalMessage(String text, Dialog dialog) {
        long timestamp = System.currentTimeMillis();
        String key     = "subshop_msg_" + businessId + "_" + timestamp;
        String value   = employeeName + ": " + text;

        // Save in SBMSPreferences so the main account can read it
        android.content.SharedPreferences sp = getSharedPreferences("SBMSPreferences",
                Context.MODE_PRIVATE);
        sp.edit().putString(key, value).apply();

        // Increment unread count for the business owner (stored under businessId)
        int current = sp.getInt("owner_unread_" + businessId, 0);
        sp.edit().putInt("owner_unread_" + businessId, current + 1).apply();

        if (dialog != null && dialog.isShowing()) dialog.dismiss();
        Toast.makeText(this, "Saved on this device; the owner has not received it yet.", Toast.LENGTH_LONG).show();
    }

    // ─────────────────────────────────────────────────────────────
    //  Notification badge
    // ─────────────────────────────────────────────────────────────

    private void updateNotificationBadge() {
        if (tvNotificationBadge == null || notificationBadgeContainer == null) return;

        apiService.getEmployeeMessageUnreadCount(businessId, employeeId).enqueue(new Callback<java.util.Map<String, Long>>() {
            @Override
            public void onResponse(Call<java.util.Map<String, Long>> call, Response<java.util.Map<String, Long>> response) {
                int count = 0;
                if (response.isSuccessful() && response.body() != null) {
                    Long unread = response.body().get("unreadCount");
                    count = unread == null ? 0 : unread.intValue();
                }

                if (count > 0) {
                    notificationBadgeContainer.setVisibility(View.VISIBLE);
                    tvNotificationBadge.setText(count > 99 ? "99+" : String.valueOf(count));
                } else {
                    notificationBadgeContainer.setVisibility(View.GONE);
                }
            }

            @Override
            public void onFailure(Call<java.util.Map<String, Long>> call, Throwable t) {
                notificationBadgeContainer.setVisibility(View.GONE);
            }
        });
    }

    private void openChat() {
        apiService.markAllEmployeeMessagesRead(businessId, employeeId).enqueue(new Callback<java.util.Map<String, String>>() {
            @Override
            public void onResponse(Call<java.util.Map<String, String>> call, Response<java.util.Map<String, String>> response) {}
            @Override
            public void onFailure(Call<java.util.Map<String, String>> call, Throwable t) {}
        });
        Intent intent = new Intent(this, ChatActivity.class);
        intent.putExtra("business_id", businessId);
        intent.putExtra("employee_id", employeeId);
        intent.putExtra("is_admin", false);
        startActivity(intent);
    }

    private void openNotificationsTarget() {
        apiService.getEmployeeMessages(businessId, employeeId).enqueue(new Callback<java.util.List<SubshopMessage>>() {
            @Override
            public void onResponse(Call<java.util.List<SubshopMessage>> call, Response<java.util.List<SubshopMessage>> response) {
                boolean hasCommissionNotice = false;
                if (response.isSuccessful() && response.body() != null) {
                    for (SubshopMessage msg : response.body()) {
                        if ("OWNER".equalsIgnoreCase(msg.getSenderRole())
                                && !msg.isReadByEmployee()
                                && ("COMMISSION".equalsIgnoreCase(msg.getMessageType())
                                || (msg.getMessageText() != null && msg.getMessageText().toLowerCase().contains("commission")))) {
                            hasCommissionNotice = true;
                            break;
                        }
                    }
                }
                if (hasCommissionNotice) {
                    apiService.markAllEmployeeMessagesRead(businessId, employeeId).enqueue(new Callback<java.util.Map<String, String>>() {
                        @Override
                        public void onResponse(Call<java.util.Map<String, String>> call, Response<java.util.Map<String, String>> response) {}
                        @Override
                        public void onFailure(Call<java.util.Map<String, String>> call, Throwable t) {}
                    });
                    Intent i = new Intent(SubshopDashboardActivity.this, SubshopCommissionsActivity.class);
                    i.putExtra("business_id", businessId);
                    i.putExtra("employee_id", employeeId);
                    startActivity(i);
                } else {
                    openChat();
                }
            }

            @Override
            public void onFailure(Call<java.util.List<SubshopMessage>> call, Throwable t) {
                openChat();
            }
        });
    }

    // ─────────────────────────────────────────────────────────────
    //  Logout
    // ─────────────────────────────────────────────────────────────

    public void logout() {
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.logout))
                .setMessage(getString(R.string.confirm_logout))
                .setPositiveButton(getString(R.string.yes), (d, w) -> {
                    prefsManager.setSubshopMode(false);
                    Intent intent = new Intent(this, com.example.sbms.MainActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                })
                .setNegativeButton(getString(R.string.cancel), null)
                .show();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.subshop_toolbar_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == R.id.action_refresh_subshop) {
            if (swipeRefreshLayout != null) {
                swipeRefreshLayout.setRefreshing(true);
            }
            loadDashboardData();
            updateNotificationBadge();
            if (swipeRefreshLayout != null) {
                swipeRefreshLayout.postDelayed(() -> swipeRefreshLayout.setRefreshing(false), 900);
            }
            Toast.makeText(this, getString(R.string.refresh), Toast.LENGTH_SHORT).show();
            return true;
        } else if (item.getItemId() == R.id.action_clear_notifications_subshop) {
            new AlertDialog.Builder(this)
                    .setTitle(getString(R.string.clear_notifications_title))
                    .setMessage(getString(R.string.clear_subshop_notifications_message))
                    .setPositiveButton(getString(R.string.clear_all), (d, w) -> clearSubshopNotifications())
                    .setNegativeButton(getString(R.string.cancel), null)
                    .show();
            return true;
        } else if (item.getItemId() == R.id.action_logout_subshop) {
            logout();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void clearSubshopNotifications() {
        apiService.markAllEmployeeMessagesRead(businessId, employeeId).enqueue(new Callback<java.util.Map<String, String>>() {
            @Override
            public void onResponse(Call<java.util.Map<String, String>> call, Response<java.util.Map<String, String>> response) {
                if (notificationBadgeContainer != null) notificationBadgeContainer.setVisibility(View.GONE);
                Toast.makeText(SubshopDashboardActivity.this, getString(R.string.notifications_cleared), Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onFailure(Call<java.util.Map<String, String>> call, Throwable t) {
                if (notificationBadgeContainer != null) notificationBadgeContainer.setVisibility(View.GONE);
                Toast.makeText(SubshopDashboardActivity.this, getString(R.string.notifications_cleared_local_fallback), Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public boolean onSupportNavigateUp() {
        return false;
    }
}
