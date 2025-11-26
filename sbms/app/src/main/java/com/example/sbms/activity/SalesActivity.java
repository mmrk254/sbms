package com.example.sbms.activity;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.annotation.RequiresPermission;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.sbms.R;
import com.example.sbms.api.ApiClient;
import com.example.sbms.api.ApiService;
import com.example.sbms.data.SalesRepository;
import com.example.sbms.model.SaleRecord;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class SalesActivity extends AppCompatActivity {
    private RecyclerView recyclerView;
    private SalesAdapter adapter;
    private ProgressBar progressBar;
    private TextView tvEmpty;
    private long businessId;
    private boolean showTodayOnly = false;
    private final List<SaleRecord> allSales = new ArrayList<>();

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sales);

        recyclerView = findViewById(R.id.rv_sales);
        progressBar = findViewById(R.id.progress_bar);
        tvEmpty = findViewById(R.id.tv_empty);

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new SalesAdapter(new ArrayList<>());
        recyclerView.setAdapter(adapter);

        businessId = getSharedPreferences("user_prefs", MODE_PRIVATE)
                .getLong("business_id", -1);

        if (businessId == -1) {
            Toast.makeText(this, "Business ID not found!", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        loadSalesFromApi();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_sales, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_toggle_today) {
            showTodayOnly = !showTodayOnly;
            item.setTitle(showTodayOnly ? "Show All" : "Show Today");
            filterAndDisplaySales();
            return true;
        } else if (id == R.id.action_refresh) {
            Toast.makeText(this, "Refreshing sales...", Toast.LENGTH_SHORT).show();
            loadSalesFromApi();
            return true;
        } else if (id == R.id.action_export) {
            Toast.makeText(this, "Export feature coming soon!", Toast.LENGTH_SHORT).show();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    // ✅ Load sales from API
    private void loadSalesFromApi() {
        progressBar.setVisibility(View.VISIBLE);
        tvEmpty.setVisibility(View.GONE);

        ApiService api = ApiClient.getRetrofitInstance().create(ApiService.class);
        Call<List<SaleRecord>> call = api.getSalesForBusiness(businessId);

        call.enqueue(new Callback<List<SaleRecord>>() {
            @Override
            public void onResponse(Call<List<SaleRecord>> call, Response<List<SaleRecord>> response) {
                progressBar.setVisibility(View.GONE);

                if (response.isSuccessful() && response.body() != null) {
                    allSales.clear();

                    // ✅ Ensure numeric consistency
                    for (SaleRecord dto : response.body()) {
                        if (dto.getAmountPaidKes() == null) {
                            dto.setAmountPaidKes(0.0);
                        }
                        allSales.add(dto);
                    }

                    filterAndDisplaySales();

                    // 🔔 Notify for the latest sale if new
                    long lastNotified = getSharedPreferences("prefs", MODE_PRIVATE)
                            .getLong("last_sale_time", 0);

                    if (!allSales.isEmpty()) {
                        SaleRecord latest = allSales.get(0); // Assuming first is latest
                        if (latest.getTimestampMillis() != null && latest.getTimestampMillis() > lastNotified) {
                            showSaleNotification(latest);
                            getSharedPreferences("prefs", MODE_PRIVATE).edit()
                                    .putLong("last_sale_time", latest.getTimestampMillis())
                                    .apply();
                        }
                    }

                } else {
                    tvEmpty.setVisibility(View.VISIBLE);
                    tvEmpty.setText("No sales found.");
                }
            }

            @Override
            public void onFailure(Call<List<SaleRecord>> call, Throwable t) {
                progressBar.setVisibility(View.GONE);
                tvEmpty.setVisibility(View.VISIBLE);
                tvEmpty.setText("Failed to load sales.\n" + t.getMessage());

                // Fallback to local database if API fails
                loadSalesFromLocalDb();
            }
        });
    }

    // ✅ Load offline data
    private void loadSalesFromLocalDb() {
        List<SaleRecord> localSales = new SalesRepository(this).getSalesForBusiness(businessId);
        if (localSales != null && !localSales.isEmpty()) {
            allSales.clear();
            allSales.addAll(localSales);
            filterAndDisplaySales();
            Toast.makeText(this, "Showing offline data", Toast.LENGTH_SHORT).show();
        } else {
            tvEmpty.setVisibility(View.VISIBLE);
            tvEmpty.setText("No local sales data available.");
        }
    }

    // ✅ Filter sales by date
    private void filterAndDisplaySales() {
        List<SaleRecord> filtered = new ArrayList<>();

        if (showTodayOnly) {
            Calendar c = Calendar.getInstance();
            c.set(Calendar.HOUR_OF_DAY, 0);
            c.set(Calendar.MINUTE, 0);
            c.set(Calendar.SECOND, 0);
            c.set(Calendar.MILLISECOND, 0);
            long start = c.getTimeInMillis();
            long end = start + 24L * 60 * 60 * 1000;

            for (SaleRecord s : allSales) {
                if (s.getTimestampMillis() >= start && s.getTimestampMillis() < end) {
                    filtered.add(s);
                }
            }
        } else {
            filtered.addAll(allSales);
        }

        adapter.update(filtered);
        tvEmpty.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
        if (filtered.isEmpty()) tvEmpty.setText("No sales to show.");
    }

    // ✅ Notification for new sale
    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    private void showSaleNotification(SaleRecord sale) {
        String channelId = "sales_channel";
        NotificationManager notificationManager =
                (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);

        // Create channel for Android 8+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    channelId,
                    "Sales Notifications",
                    NotificationManager.IMPORTANCE_HIGH
            );
            channel.setDescription("Notifications for new sales");
            notificationManager.createNotificationChannel(channel);
        }

        // Intent to open receipt
        Intent intent = new Intent(this, ReceiptActivity.class);
        intent.putExtra("product_name", sale.productName);
        intent.putExtra("customer_name", sale.getCustomerName());
        intent.putExtra("quantity", sale.getQuantity());
        intent.putExtra("amount_paid", sale.getAmountPaidKes());
        intent.putExtra("category", sale.getCategory());

        PendingIntent pendingIntent = PendingIntent.getActivity(
                this,
                sale.getTimestampMillis() != null ? sale.getTimestampMillis().intValue() : 0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, channelId)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("New Sale: " + sale.productName)
                .setContentText("Sold to " + sale.getCustomerName() + " • KES " + sale.getAmountPaidKes())
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true);

        NotificationManagerCompat.from(this)
                .notify((int) System.currentTimeMillis(), builder.build());
    }

    // ✅ RecyclerView Adapter
    static class SalesAdapter extends RecyclerView.Adapter<SalesAdapter.VH> {
        private final List<SaleRecord> data;
        SalesAdapter(List<SaleRecord> data) { this.data = data; }

        void update(List<SaleRecord> items) {
            data.clear();
            data.addAll(items);
            notifyDataSetChanged();
        }

        @Override
        public VH onCreateViewHolder(android.view.ViewGroup parent, int viewType) {
            View v = android.view.LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_sale, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(VH h, int pos) {
            h.bind(data.get(pos));
        }

        @Override
        public int getItemCount() {
            return data.size();
        }

        static class VH extends RecyclerView.ViewHolder {
            TextView tvTitle, tvSubtitle, tvTime;

            VH(View itemView) {
                super(itemView);
                tvTitle = itemView.findViewById(R.id.tv_title);
                tvSubtitle = itemView.findViewById(R.id.tv_subtitle);
                tvTime = itemView.findViewById(R.id.tv_time);
            }

            void bind(SaleRecord s) {
                tvTitle.setText(s.getQuantity() + " x " + s.productName + "  •  KES " + s.getAmountPaidKes());
                tvSubtitle.setText("Customer: " + s.getCustomerName() + "  •  Category: " + s.getCategory());
                tvTime.setText(DateFormat.format("yyyy-MM-dd HH:mm", s.getTimestampMillis()));
            }
        }
    }
}
