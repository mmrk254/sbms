package com.example.sbms.activity;

import android.Manifest;
import android.app.DatePickerDialog;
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
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.sbms.R;
import com.example.sbms.api.ApiClient;
import com.example.sbms.api.ApiService;
import com.example.sbms.data.SalesRepository;
import com.example.sbms.model.Product;
import com.example.sbms.model.SaleRecord;
import com.example.sbms.utils.PreferencesManager;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class SalesActivity extends AppCompatActivity {
    private static final int FILTER_ALL_TIME = 0;
    private static final int FILTER_TODAY = 1;
    private static final int FILTER_TIMELINE = 2;

    private RecyclerView recyclerView;
    private SalesAdapter adapter;
    private ProgressBar progressBar;
    private TextView tvEmpty;
    private TextView tvTimelineHint;
    private long businessId;
    private long employeeId = -1L;
    private boolean subshopMode = false;
    private int selectedFilterMode = FILTER_ALL_TIME;
    private long rangeStartMillis = -1L;
    private long rangeEndMillis = -1L;
    private final List<SaleRecord> allSales = new ArrayList<>();

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sales);

        recyclerView = findViewById(R.id.rv_sales);
        progressBar = findViewById(R.id.progress_bar);
        tvEmpty = findViewById(R.id.tv_empty);
        tvTimelineHint = findViewById(R.id.tv_timeline_hint);
        setupToolbar();

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new SalesAdapter(new ArrayList<>());
        recyclerView.setAdapter(adapter);

        PreferencesManager prefsManager = new PreferencesManager(this);
        businessId = getIntent().getLongExtra("business_id", -1L);
        if (businessId == -1L) {
            businessId = prefsManager.getBusinessId();
        }
        if (businessId == -1L) {
            businessId = getSharedPreferences("user_prefs", MODE_PRIVATE).getLong("business_id", -1L);
        }
        subshopMode = getIntent().getBooleanExtra("subshop_mode", false) || prefsManager.isSubshopMode();
        employeeId = getIntent().getLongExtra("employee_id", -1L);
        if (employeeId == -1L && subshopMode) {
            employeeId = prefsManager.getSubshopEmployeeId();
        }

        if (businessId == -1) {
            Toast.makeText(this, "Business ID not found!", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        loadSalesFromApi();
    }

    private void setupToolbar() {
        Toolbar toolbar = findViewById(R.id.toolbar);
        if (toolbar != null) {
            setSupportActionBar(toolbar);
            if (getSupportActionBar() != null) {
                getSupportActionBar().setDisplayHomeAsUpEnabled(true);
                getSupportActionBar().setTitle(R.string.sales);
            }
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_sales, menu);
        updateFilterMenuState(menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == android.R.id.home) {
            onBackPressed();
            return true;
        } else if (id == R.id.action_filter_all_time) {
            selectedFilterMode = FILTER_ALL_TIME;
            rangeStartMillis = -1L;
            rangeEndMillis = -1L;
            item.setChecked(true);
            filterAndDisplaySales();
            invalidateOptionsMenu();
            Toast.makeText(this, "Showing all-time sales", Toast.LENGTH_SHORT).show();
            return true;
        } else if (id == R.id.action_filter_today) {
            selectedFilterMode = FILTER_TODAY;
            item.setChecked(true);
            filterAndDisplaySales();
            invalidateOptionsMenu();
            Toast.makeText(this, "Showing today only", Toast.LENGTH_SHORT).show();
            return true;
        } else if (id == R.id.action_filter_timeline) {
            pickDateTimeline();
            return true;
        } else if (id == R.id.action_refresh) {
            Toast.makeText(this, "Refreshing sales...", Toast.LENGTH_SHORT).show();
            loadSalesFromApi();
            return true;
        } else if (id == R.id.action_export) {
            shareSalesCsv();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void shareSalesCsv() {
        List<SaleRecord> salesToExport = getFilteredSales();
        if (salesToExport.isEmpty()) {
            Toast.makeText(this, "There are no sales in the selected period", Toast.LENGTH_SHORT).show();
            return;
        }
        StringBuilder csv = new StringBuilder("Sale ID,Product,Customer,Quantity,Amount KES,Payment Method,Reference,Date\n");
        java.text.SimpleDateFormat dateFormat = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault());
        for (SaleRecord sale : salesToExport) {
            csv.append(csvCell(String.valueOf(sale.getId()))).append(',')
                    .append(csvCell(sale.getProductName())).append(',')
                    .append(csvCell(sale.getCustomerName())).append(',')
                    .append(csvCell(String.valueOf(sale.getQuantity() == null ? 0 : sale.getQuantity()))).append(',')
                    .append(csvCell(String.format(java.util.Locale.US, "%.2f", sale.getAmountPaidKes()))).append(',')
                    .append(csvCell(sale.getPaymentMethod())).append(',')
                    .append(csvCell(sale.getReferenceNumber())).append(',')
                    .append(csvCell(sale.getTimestampMillis() == null ? "" : dateFormat.format(sale.getTimestampMillis())))
                    .append('\n');
        }
        try {
            java.io.File exportDir = new java.io.File(getCacheDir(), "exports");
            if (!exportDir.exists() && !exportDir.mkdirs()) throw new java.io.IOException("Could not create export folder");
            java.io.File file = new java.io.File(exportDir, "sbms_sales_" + System.currentTimeMillis() + ".csv");
            try (java.io.FileOutputStream output = new java.io.FileOutputStream(file)) {
                output.write(csv.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }
            android.net.Uri uri = androidx.core.content.FileProvider.getUriForFile(
                    this, getPackageName() + ".fileprovider", file);
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("text/csv");
            share.putExtra(Intent.EXTRA_STREAM, uri);
            share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(share, "Share sales export"));
        } catch (Exception error) {
            Toast.makeText(this, "Could not prepare the sales export", Toast.LENGTH_LONG).show();
        }
    }

    private String csvCell(String value) {
        if (value == null) value = "";
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    // ✅ Load sales from API
    private void loadSalesFromApi() {
        progressBar.setVisibility(View.VISIBLE);
        tvEmpty.setVisibility(View.GONE);

        ApiService api = ApiClient.getRetrofitInstance().create(ApiService.class);
        Call<List<SaleRecord>> call;
        if (subshopMode && employeeId > 0) {
            call = api.getSalesForEmployee(businessId, employeeId);
        } else {
            call = api.getSalesForBusiness(businessId);
        }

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
                        if (dto.productName == null || dto.productName.trim().isEmpty()) {
                            dto.productName = "Product";
                        }
                        allSales.add(dto);
                    }
                    Collections.sort(allSales, (a, b) -> {
                        Long aTs = a.getTimestampMillis();
                        Long bTs = b.getTimestampMillis();
                        long left = bTs != null ? bTs : 0L;
                        long right = aTs != null ? aTs : 0L;
                        return Long.compare(left, right);
                    });

                    enrichMissingProductNames();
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

    private void enrichMissingProductNames() {
        boolean hasMissing = false;
        for (SaleRecord sale : allSales) {
            String name = sale.productName;
            if (name == null || name.trim().isEmpty() || "Product".equalsIgnoreCase(name.trim())) {
                hasMissing = true;
                break;
            }
        }
        if (!hasMissing) return;

        ApiService api = ApiClient.getRetrofitInstance().create(ApiService.class);
        api.getAllProducts(businessId).enqueue(new Callback<List<Product>>() {
            @Override
            public void onResponse(Call<List<Product>> call, Response<List<Product>> response) {
                if (!response.isSuccessful() || response.body() == null) return;
                Map<Long, String> namesById = new HashMap<>();
                for (Product p : response.body()) {
                    if (p.getId() != null && p.getName() != null && !p.getName().trim().isEmpty()) {
                        namesById.put(p.getId(), p.getName().trim());
                    }
                }
                boolean changed = false;
                for (SaleRecord sale : allSales) {
                    if (sale.getProductId() == null) continue;
                    String current = sale.productName == null ? "" : sale.productName.trim();
                    if (!current.isEmpty() && !"Product".equalsIgnoreCase(current)) continue;
                    String resolved = namesById.get(sale.getProductId());
                    if (resolved != null && !resolved.isEmpty()) {
                        sale.productName = resolved;
                        changed = true;
                    }
                }
                if (changed) filterAndDisplaySales();
            }

            @Override
            public void onFailure(Call<List<Product>> call, Throwable t) {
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
        List<SaleRecord> filtered = getFilteredSales();
        if (selectedFilterMode == FILTER_TODAY) {
            if (tvTimelineHint != null) {
                tvTimelineHint.setText("Showing today's sales.");
            }
        } else if (selectedFilterMode == FILTER_TIMELINE && rangeStartMillis >= 0L && rangeEndMillis >= rangeStartMillis) {
            if (tvTimelineHint != null) {
                java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault());
                tvTimelineHint.setText("Showing sales from " + fmt.format(new java.util.Date(rangeStartMillis))
                        + " to " + fmt.format(new java.util.Date(rangeEndMillis)) + ".");
            }
        } else {
            if (tvTimelineHint != null) {
                tvTimelineHint.setText("Showing all-time sales.");
            }
        }

        adapter.update(filtered);
        tvEmpty.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
        if (filtered.isEmpty()) tvEmpty.setText("No sales to show.");
    }

    private List<SaleRecord> getFilteredSales() {
        List<SaleRecord> filtered = new ArrayList<>();
        if (selectedFilterMode == FILTER_TODAY) {
            Calendar calendar = Calendar.getInstance();
            calendar.set(Calendar.HOUR_OF_DAY, 0);
            calendar.set(Calendar.MINUTE, 0);
            calendar.set(Calendar.SECOND, 0);
            calendar.set(Calendar.MILLISECOND, 0);
            long start = calendar.getTimeInMillis();
            long end = start + 24L * 60 * 60 * 1000;
            for (SaleRecord sale : allSales) {
                Long timestamp = sale.getTimestampMillis();
                if (timestamp != null && timestamp >= start && timestamp < end) filtered.add(sale);
            }
        } else if (selectedFilterMode == FILTER_TIMELINE
                && rangeStartMillis >= 0L && rangeEndMillis >= rangeStartMillis) {
            for (SaleRecord sale : allSales) {
                Long timestamp = sale.getTimestampMillis();
                if (timestamp != null && timestamp >= rangeStartMillis && timestamp <= rangeEndMillis) filtered.add(sale);
            }
        } else {
            filtered.addAll(allSales);
        }
        return filtered;
    }

    private void pickDateTimeline() {
        Calendar startCal = Calendar.getInstance();
        DatePickerDialog startPicker = new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {
                    Calendar s = Calendar.getInstance();
                    s.set(year, month, dayOfMonth, 0, 0, 0);
                    s.set(Calendar.MILLISECOND, 0);
                    long selectedStart = s.getTimeInMillis();
                    pickTimelineEndDate(selectedStart);
                },
                startCal.get(Calendar.YEAR),
                startCal.get(Calendar.MONTH),
                startCal.get(Calendar.DAY_OF_MONTH)
        );
        startPicker.setTitle("Select timeline start date");
        startPicker.show();
    }

    private void pickTimelineEndDate(long selectedStart) {
        Calendar endCal = Calendar.getInstance();
        DatePickerDialog endPicker = new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {
                    Calendar e = Calendar.getInstance();
                    e.set(year, month, dayOfMonth, 23, 59, 59);
                    e.set(Calendar.MILLISECOND, 999);
                    long selectedEnd = e.getTimeInMillis();

                    if (selectedEnd < selectedStart) {
                        Toast.makeText(this, "End date cannot be before start date", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    selectedFilterMode = FILTER_TIMELINE;
                    rangeStartMillis = selectedStart;
                    rangeEndMillis = selectedEnd;
                    filterAndDisplaySales();
                    invalidateOptionsMenu();
                    Toast.makeText(this, "Showing selected timeline", Toast.LENGTH_SHORT).show();
                },
                endCal.get(Calendar.YEAR),
                endCal.get(Calendar.MONTH),
                endCal.get(Calendar.DAY_OF_MONTH)
        );
        endPicker.setTitle("Select timeline end date");
        endPicker.getDatePicker().setMinDate(selectedStart);
        endPicker.show();
    }

    private void updateFilterMenuState(Menu menu) {
        MenuItem allItem = menu.findItem(R.id.action_filter_all_time);
        MenuItem todayItem = menu.findItem(R.id.action_filter_today);
        MenuItem timelineItem = menu.findItem(R.id.action_filter_timeline);
        if (allItem != null) allItem.setChecked(selectedFilterMode == FILTER_ALL_TIME);
        if (todayItem != null) todayItem.setChecked(selectedFilterMode == FILTER_TODAY);
        if (timelineItem != null) timelineItem.setChecked(selectedFilterMode == FILTER_TIMELINE);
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
                int qty = s.getQuantity() == null ? 1 : s.getQuantity();
                String product = (s.productName == null || s.productName.trim().isEmpty()) ? "Product" : s.productName;
                tvTitle.setText(qty + " x " + product + "  •  KES " + s.getAmountPaidKes());
                tvSubtitle.setText("Customer: " + s.getCustomerName() + "  •  Category: " + s.getCategory());
                tvTime.setText(DateFormat.format("yyyy-MM-dd HH:mm", s.getTimestampMillis()));
            }
        }
    }
}
