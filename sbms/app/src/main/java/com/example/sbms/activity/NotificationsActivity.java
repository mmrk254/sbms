package com.example.sbms.activity;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.sbms.R;
import com.example.sbms.api.ApiClient;
import com.example.sbms.api.ApiService;
import com.example.sbms.model.CommissionWithdrawal;
import com.example.sbms.model.SaleRecord;
import com.example.sbms.model.SubshopMessage;
import com.example.sbms.utils.LanguageHelper;
import com.example.sbms.utils.NotificationHelper;
import com.example.sbms.utils.PreferencesManager;
import com.example.sbms.utils.TimestampParser;
import com.example.sbms.utils.ThemeHelper;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class NotificationsActivity extends AppCompatActivity {

    private RecyclerView recyclerView;
    private TextView tvNoNotifications;
    private PreferencesManager prefsManager;
    private ApiService apiService;
    private long businessId;
    private long localClearCutoff = 0L;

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
        setContentView(R.layout.activity_notifications);

        businessId = getIntent().getLongExtra("business_id", prefsManager.getBusinessId());
        apiService = ApiClient.getRetrofitInstance().create(ApiService.class);

        Toolbar toolbar = findViewById(R.id.toolbar);
        if (toolbar != null) {
            setSupportActionBar(toolbar);
            if (getSupportActionBar() != null) {
                getSupportActionBar().setDisplayHomeAsUpEnabled(true);
                getSupportActionBar().setTitle(getString(R.string.notifications));
            }
        }

        recyclerView = findViewById(R.id.recyclerViewNotifications);
        tvNoNotifications = findViewById(R.id.tvNoNotifications);
        Button btnClearNotifications = findViewById(R.id.btnClearNotifications);

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        localClearCutoff = getSharedPreferences(NotificationHelper.PREF_NOTIFICATIONS, MODE_PRIVATE)
                .getLong("notifications_cleared_until_" + businessId, 0L);

        if (btnClearNotifications != null) {
            btnClearNotifications.setOnClickListener(v -> new androidx.appcompat.app.AlertDialog.Builder(this)
                    .setTitle(getString(R.string.clear_notifications_title))
                    .setMessage(getString(R.string.clear_notifications_message))
                    .setPositiveButton(getString(R.string.clear_all), (d, w) -> clearNotificationsLocal())
                    .setNegativeButton(getString(R.string.cancel), null)
                    .show());
        }

        NotificationHelper.ensureChannel(this);
        clearOwnerUnreadBadge();
        loadAllNotifications();
    }

    private void loadAllNotifications() {
        List<NotificationItem> items = new ArrayList<>();
        loadMessagesFromBackend(items);
    }

    private void loadMessagesFromBackend(List<NotificationItem> items) {
        apiService.getBusinessMessages(businessId).enqueue(new retrofit2.Callback<List<SubshopMessage>>() {
            @Override
            public void onResponse(retrofit2.Call<List<SubshopMessage>> call, retrofit2.Response<List<SubshopMessage>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    for (SubshopMessage msg : response.body()) {
                        String role = msg.getSenderRole() != null ? msg.getSenderRole() : "";
                        if ("OWNER".equalsIgnoreCase(role)) continue;

                        int type = "CUSTOMER".equalsIgnoreCase(role)
                                ? NotificationItem.TYPE_ORDER
                                : NotificationItem.TYPE_MESSAGE;

                        NotificationItem item = new NotificationItem(
                                type,
                                NotificationHelper.buildMessageTitle(msg),
                                NotificationHelper.buildMessageDetail(msg),
                                parseTimestamp(msg.getCreatedAt())
                        );
                        if (item.timestamp <= localClearCutoff) continue;
                        item.messageId = msg.getId();
                        item.employeeId = msg.getEmployeeId();
                        item.senderName = msg.getSenderName();
                        item.unread = !msg.isReadByOwner() && !isNotificationRead(getNotificationKey(item));
                        items.add(item);
                    }
                } else {
                    loadLegacyLocalMessages(items);
                }
                appendPendingCommissionsThenRender(items);
            }

            @Override
            public void onFailure(retrofit2.Call<List<SubshopMessage>> call, Throwable t) {
                loadLegacyLocalMessages(items);
                appendPendingCommissionsThenRender(items);
            }
        });
    }

    private void appendPendingCommissionsThenRender(List<NotificationItem> items) {
        apiService.getPendingCommissionWithdrawals(businessId).enqueue(new retrofit2.Callback<List<CommissionWithdrawal>>() {
            @Override
            public void onResponse(retrofit2.Call<List<CommissionWithdrawal>> call, retrofit2.Response<List<CommissionWithdrawal>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    for (CommissionWithdrawal withdrawal : response.body()) {
                        NotificationItem item = new NotificationItem(
                                NotificationItem.TYPE_COMMISSION,
                                "Commission withdrawal request",
                                NotificationHelper.buildCommissionDetail(withdrawal),
                                parseTimestamp(withdrawal.getCreatedAt())
                        );
                        if (item.timestamp <= localClearCutoff) continue;
                        item.commissionWithdrawalId = withdrawal.getId();
                        item.unread = !isNotificationRead(getNotificationKey(item));
                        items.add(item);
                    }
                }
                appendSalesAndRender(items);
            }

            @Override
            public void onFailure(retrofit2.Call<List<CommissionWithdrawal>> call, Throwable t) {
                appendSalesAndRender(items);
            }
        });
    }

    private void loadLegacyLocalMessages(List<NotificationItem> items) {
        SharedPreferences sp = getSharedPreferences("SBMSPreferences", Context.MODE_PRIVATE);
        Map<String, ?> allPrefs = sp.getAll();
        String msgPrefix = "subshop_msg_" + businessId + "_";
        for (Map.Entry<String, ?> entry : allPrefs.entrySet()) {
            if (!entry.getKey().startsWith(msgPrefix)) continue;
            String key = entry.getKey();
            String value = entry.getValue() != null ? entry.getValue().toString() : "";
            long timestamp = 0L;
            try {
                timestamp = Long.parseLong(key.replace(msgPrefix, ""));
            } catch (NumberFormatException ignored) {
            }
            if (timestamp <= localClearCutoff) continue;
            NotificationItem item = new NotificationItem(
                    NotificationItem.TYPE_MESSAGE,
                    "Message from Subshop",
                    value,
                    timestamp
            );
            item.unread = !isNotificationRead(getNotificationKey(item));
            items.add(item);
        }
    }

    private void appendSalesAndRender(List<NotificationItem> items) {
        apiService.getSalesForBusiness(businessId).enqueue(new retrofit2.Callback<List<SaleRecord>>() {
            @Override
            public void onResponse(retrofit2.Call<List<SaleRecord>> call, retrofit2.Response<List<SaleRecord>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    int limit = Math.min(20, response.body().size());
                    for (int i = 0; i < limit; i++) {
                        SaleRecord sale = response.body().get(i);
                        long timestamp = sale.getTimestampMillis() != null ? sale.getTimestampMillis() : 0L;
                        if (timestamp <= localClearCutoff) continue;

                        NotificationItem item = new NotificationItem(
                                NotificationItem.TYPE_SALE,
                                NotificationHelper.buildSaleTitle(sale),
                                NotificationHelper.buildSaleDetail(sale),
                                timestamp
                        );
                        item.saleId = sale.getId();
                        item.unread = !isNotificationRead(getNotificationKey(item));
                        items.add(item);
                    }
                }
                renderNotifications(items);
            }

            @Override
            public void onFailure(retrofit2.Call<List<SaleRecord>> call, Throwable t) {
                android.util.Log.e("NotificationsActivity", "Error loading sales: " + t.getMessage());
                renderNotifications(items);
            }
        });
    }

    private void renderNotifications(List<NotificationItem> items) {
        Collections.sort(items, (a, b) -> Long.compare(b.timestamp, a.timestamp));

        if (items.isEmpty()) {
            tvNoNotifications.setVisibility(View.VISIBLE);
            recyclerView.setVisibility(View.GONE);
        } else {
            tvNoNotifications.setVisibility(View.GONE);
            recyclerView.setVisibility(View.VISIBLE);
            recyclerView.setAdapter(new NotificationAdapter(items));
        }
    }

    private long parseTimestamp(String createdAt) {
        return TimestampParser.parseToMillis(createdAt);
    }

    private void clearOwnerUnreadBadge() {
        SharedPreferences sp = getSharedPreferences("SBMSPreferences", Context.MODE_PRIVATE);
        sp.edit().putInt("owner_unread_" + businessId, 0).apply();
    }

    private void clearNotificationsLocal() {
        long now = System.currentTimeMillis();
        localClearCutoff = now;
        SharedPreferences sp = getSharedPreferences(NotificationHelper.PREF_NOTIFICATIONS, Context.MODE_PRIVATE);
        sp.edit().putLong("notifications_cleared_until_" + businessId, now).apply();
        clearOwnerUnreadBadge();
        recyclerView.setAdapter(new NotificationAdapter(new ArrayList<>()));
        tvNoNotifications.setVisibility(View.VISIBLE);
        recyclerView.setVisibility(View.GONE);
        Toast.makeText(this, getString(R.string.notifications_cleared_local), Toast.LENGTH_SHORT).show();
    }

    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return true;
    }

    private String getNotificationKey(NotificationItem item) {
        if (item == null) return "unknown";
        if (item.messageId != null) return "msg_" + item.messageId;
        if (item.commissionWithdrawalId != null) return "commission_" + item.commissionWithdrawalId;
        if (item.saleId != null) return "sale_" + item.saleId;
        return item.type + "_" + item.timestamp + "_" + item.title;
    }

    private boolean isNotificationRead(String key) {
        return getSharedPreferences(NotificationHelper.PREF_NOTIFICATIONS, MODE_PRIVATE)
                .getBoolean("notification_read_" + businessId + "_" + key, false);
    }

    private void markNotificationRead(NotificationItem item) {
        if (item == null) return;
        item.unread = false;
        getSharedPreferences(NotificationHelper.PREF_NOTIFICATIONS, MODE_PRIVATE)
                .edit()
                .putBoolean("notification_read_" + businessId + "_" + getNotificationKey(item), true)
                .apply();
        clearOwnerUnreadBadge();
    }

    static class NotificationItem {
        static final int TYPE_SALE = 0;
        static final int TYPE_MESSAGE = 1;
        static final int TYPE_COMMISSION = 2;
        static final int TYPE_ORDER = 3;

        int type;
        String title;
        String detail;
        long timestamp;
        Long commissionWithdrawalId;
        Long messageId;
        Long saleId;
        Long employeeId;
        String senderName;
        boolean unread;

        NotificationItem(int type, String title, String detail, long timestamp) {
            this.type = type;
            this.title = title;
            this.detail = detail;
            this.timestamp = timestamp;
        }
    }

    class NotificationAdapter extends RecyclerView.Adapter<NotificationAdapter.VH> {

        private final List<NotificationItem> items;
        private final SimpleDateFormat sdf = new SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault());

        NotificationAdapter(List<NotificationItem> items) {
            this.items = items;
        }

        @Override
        public VH onCreateViewHolder(ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_notification, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(VH holder, int position) {
            NotificationItem item = items.get(position);
            holder.tvTitle.setText(item.title);
            holder.tvDetail.setText(item.detail);
            holder.tvTime.setText(item.timestamp > 0 ? sdf.format(new Date(item.timestamp)) : "");
            holder.itemView.setAlpha(item.unread ? 1.0f : 0.72f);
            holder.itemView.setBackgroundColor(item.unread ? 0x11FFD54F : 0x00000000);

            if (item.type == NotificationItem.TYPE_MESSAGE) {
                holder.tvTypeBadge.setText("MSG");
                holder.tvTypeBadge.setBackgroundResource(R.drawable.badge_mpesa);
                holder.itemView.setOnClickListener(v -> {
                    if (item.messageId != null && item.unread) markMessageReadOnly(item, holder);
                    long businessId = new PreferencesManager(v.getContext()).getBusinessId();
                    if (item.employeeId == null || item.employeeId <= 0) return;
                    android.content.Intent intent = new android.content.Intent(v.getContext(), ChatActivity.class);
                    intent.putExtra("business_id", businessId);
                    intent.putExtra("employee_id", item.employeeId);
                    intent.putExtra("employee_name", item.senderName);
                    intent.putExtra("is_admin", true);
                    v.getContext().startActivity(intent);
                });
            } else if (item.type == NotificationItem.TYPE_ORDER) {
                holder.tvTypeBadge.setText("ORD");
                holder.tvTypeBadge.setBackgroundResource(R.drawable.badge_cash);
                holder.itemView.setOnClickListener(v -> {
                    if (item.messageId != null && item.unread) {
                        ApiService api = ApiClient.getRetrofitInstance().create(ApiService.class);
                        api.markMessageRead(item.messageId).enqueue(new retrofit2.Callback<Map<String, String>>() {
                            @Override
                            public void onResponse(retrofit2.Call<Map<String, String>> call, retrofit2.Response<Map<String, String>> response) {
                                markNotificationRead(item);
                                notifyItemChanged(holder.getBindingAdapterPosition());
                            }

                            @Override
                            public void onFailure(retrofit2.Call<Map<String, String>> call, Throwable t) {
                            }
                        });
                    } else {
                        markNotificationRead(item);
                        notifyItemChanged(holder.getBindingAdapterPosition());
                    }
                    clearOwnerBadgeOnly(v.getContext());
                });
            } else if (item.type == NotificationItem.TYPE_COMMISSION) {
                holder.tvTypeBadge.setText("COM");
                holder.tvTypeBadge.setBackgroundResource(R.drawable.badge_cash);
                holder.itemView.setOnClickListener(v -> {
                    if (item.commissionWithdrawalId == null) return;
                    showCommissionDecisionDialog(v.getContext(), item, holder.getBindingAdapterPosition());
                    clearOwnerBadgeOnly(v.getContext());
                });
            } else {
                holder.tvTypeBadge.setText("SALE");
                holder.tvTypeBadge.setBackgroundResource(R.drawable.badge_cash);
                holder.itemView.setOnClickListener(v -> {
                    markNotificationRead(item);
                    notifyItemChanged(holder.getBindingAdapterPosition());
                });
            }
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        private void showCommissionDecisionDialog(Context context, NotificationItem item, int position) {
            android.widget.EditText etReason = new android.widget.EditText(context);
            etReason.setHint("Reason (optional)");
            new androidx.appcompat.app.AlertDialog.Builder(context)
                    .setTitle("Payout commission?")
                    .setView(etReason)
                    .setPositiveButton("Yes", (d, w) -> submitCommissionDecision(context, item, position, true, etReason.getText() == null ? "" : etReason.getText().toString().trim()))
                    .setNegativeButton("No", (d, w) -> submitCommissionDecision(context, item, position, false, etReason.getText() == null ? "" : etReason.getText().toString().trim()))
                    .show();
        }

        private void submitCommissionDecision(Context context, NotificationItem item, int position, boolean approved, String reason) {
            ApiService api = ApiClient.getRetrofitInstance().create(ApiService.class);
            java.util.Map<String, Object> body = new java.util.HashMap<>();
            body.put("approved", approved);
            body.put("reason", reason);
            api.reviewCommissionWithdrawal(item.commissionWithdrawalId, body).enqueue(new retrofit2.Callback<CommissionWithdrawal>() {
                @Override
                public void onResponse(retrofit2.Call<CommissionWithdrawal> call, retrofit2.Response<CommissionWithdrawal> response) {
                    markNotificationRead(item);
                    if (position >= 0 && position < items.size()) notifyItemChanged(position);
                    Toast.makeText(context, response.isSuccessful()
                            ? (approved ? "Commission payout marked paid" : "Commission payout rejected")
                            : "Failed to update payout", Toast.LENGTH_SHORT).show();
                }

                @Override
                public void onFailure(retrofit2.Call<CommissionWithdrawal> call, Throwable t) {
                    Toast.makeText(context, "Network error", Toast.LENGTH_SHORT).show();
                }
            });
        }

        private void clearOwnerBadgeOnly(Context context) {
            long businessId = new PreferencesManager(context).getBusinessId();
            context.getSharedPreferences("SBMSPreferences", Context.MODE_PRIVATE)
                    .edit()
                    .putInt("owner_unread_" + businessId, 0)
                    .apply();
        }

        private void markMessageReadOnly(NotificationItem item, VH holder) {
            ApiService api = ApiClient.getRetrofitInstance().create(ApiService.class);
            api.markMessageRead(item.messageId).enqueue(new retrofit2.Callback<Map<String, String>>() {
                @Override
                public void onResponse(retrofit2.Call<Map<String, String>> call, retrofit2.Response<Map<String, String>> response) {
                    markNotificationRead(item);
                    notifyItemChanged(holder.getBindingAdapterPosition());
                }

                @Override
                public void onFailure(retrofit2.Call<Map<String, String>> call, Throwable t) {
                }
            });
        }

        class VH extends RecyclerView.ViewHolder {
            TextView tvTitle;
            TextView tvDetail;
            TextView tvTime;
            TextView tvTypeBadge;

            VH(View v) {
                super(v);
                tvTitle = v.findViewById(R.id.tvNotificationTitle);
                tvDetail = v.findViewById(R.id.tvNotificationDetail);
                tvTime = v.findViewById(R.id.tvNotificationTime);
                tvTypeBadge = v.findViewById(R.id.tvNotificationBadge);
            }
        }
    }

}
