package com.example.sbms.activity;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.sbms.R;
import com.example.sbms.adapter.SimpleListAdapter;
import com.example.sbms.api.ApiClient;
import com.example.sbms.api.ApiService;
import com.example.sbms.model.CustomerOrder;
import com.example.sbms.model.CustomerOrderItem;
import com.example.sbms.utils.TimestampParser;
import com.google.android.material.chip.ChipGroup;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class OrdersOverviewActivity extends AppCompatActivity {

    private ApiService apiService;
    private long businessId;
    private final List<CustomerOrder> allOrders = new ArrayList<>();
    private SimpleListAdapter adapterMain;
    private SimpleListAdapter adapterNew;
    private SimpleListAdapter adapterReviews;
    private String filter = "PENDING_CONFIRM";
    private TextView tvTrendSummary;
    private com.example.sbms.view.SalesChartView ordersTrendChart;
    private long localClearCutoff = 0L;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_orders_overview);

        apiService = ApiClient.getRetrofitInstance().create(ApiService.class);
        businessId = getIntent().getLongExtra("business_id", -1L);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("Orders Overview");
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        RecyclerView rvMain = findViewById(R.id.rvOrdersMain);
        RecyclerView rvNew = findViewById(R.id.rvOrdersNew);
        RecyclerView rvReviews = findViewById(R.id.rvOrderReviews);
        tvTrendSummary = findViewById(R.id.tvTrendSummary);
        ordersTrendChart = findViewById(R.id.ordersTrendChart);
        rvMain.setLayoutManager(new LinearLayoutManager(this));
        rvNew.setLayoutManager(new LinearLayoutManager(this));
        rvReviews.setLayoutManager(new LinearLayoutManager(this));
        adapterMain = new SimpleListAdapter();
        adapterNew = new SimpleListAdapter();
        adapterReviews = new SimpleListAdapter();
        rvMain.setAdapter(adapterMain);
        rvNew.setAdapter(adapterNew);
        rvReviews.setAdapter(adapterReviews);

        localClearCutoff = getSharedPreferences("SBMSPreferences", MODE_PRIVATE)
                .getLong("orders_overview_cleared_until_" + businessId, 0L);

        findViewById(R.id.btnOpenCustomerOrders).setOnClickListener(v -> {
            Intent i = new Intent(this, CustomerOrdersAdminActivity.class);
            i.putExtra("business_id", businessId);
            startActivity(i);
        });

        findViewById(R.id.btnClearOverviewLocal).setOnClickListener(v -> {
            long now = System.currentTimeMillis();
            getSharedPreferences("SBMSPreferences", MODE_PRIVATE)
                    .edit()
                    .putLong("orders_overview_cleared_until_" + businessId, now)
                    .apply();
            localClearCutoff = now;
            Toast.makeText(this, "Overview cleared on this device", Toast.LENGTH_SHORT).show();
            render();
        });

        ChipGroup group = findViewById(R.id.chipOrderFilterGroup);
        group.setOnCheckedStateChangeListener((g, checkedIds) -> {
            if (checkedIds == null || checkedIds.isEmpty()) return;
            int id = checkedIds.get(0);
            if (id == R.id.chipOrderPendingConfirm) filter = "PENDING_CONFIRM";
            else if (id == R.id.chipOrderPendingDelivery) filter = "PENDING_DELIVERY";
            else filter = "COMPLETED";
            render();
        });

        loadOrders();
    }

    private void loadOrders() {
        apiService.getCustomerOrdersForBusiness(businessId).enqueue(new Callback<List<CustomerOrder>>() {
            @Override
            public void onResponse(Call<List<CustomerOrder>> call, Response<List<CustomerOrder>> response) {
                allOrders.clear();
                if (response.isSuccessful() && response.body() != null) allOrders.addAll(response.body());
                render();
            }

            @Override
            public void onFailure(Call<List<CustomerOrder>> call, Throwable t) {
                render();
            }
        });
    }

    private void render() {
        List<String> main = new ArrayList<>();
        List<String> fresh = new ArrayList<>();
        List<String> reviews = new ArrayList<>();
        Map<String, Integer> dayCounts = new HashMap<>();
        Map<String, Integer> productCounts = new HashMap<>();
        for (CustomerOrder o : allOrders) {
            long ts = parseOrderTimestamp(o.getCreatedAt());
            if (ts > 0L && ts <= localClearCutoff) continue;
            String st = o.getOrderStatus() == null ? "" : o.getOrderStatus().toUpperCase(Locale.ROOT);
            boolean include = false;
            if ("PENDING_CONFIRM".equals(filter)) include = "PLACED".equals(st);
            else if ("PENDING_DELIVERY".equals(filter)) include = "CONFIRMED".equals(st) || "DISPATCHED".equals(st) || "READY_FOR_PICKUP".equals(st);
            else include = "COMPLETED".equals(st);
            if (include) {
                main.add("#" + o.getId() + " • " + safe(o.getCustomerName()) + " • " + safe(o.getOrderStatus()) + " • " + safe(o.getPaymentStatus()));
            }
            if ("PLACED".equals(st)) {
                fresh.add("New #" + o.getId() + " • " + safe(o.getCustomerName()) + " • " + safe(o.getPaymentStatus()));
            }
            String day = formatDay(o.getCreatedAt());
            dayCounts.put(day, dayCounts.getOrDefault(day, 0) + 1);
            if (o.getItems() != null) {
                for (CustomerOrderItem it : o.getItems()) {
                    String name = safe(it.getProductName());
                    if (!name.isEmpty()) {
                        int qty = it.getQuantity() == null ? 1 : it.getQuantity();
                        productCounts.put(name, productCounts.getOrDefault(name, 0) + qty);
                    }
                }
            }
            if (o.getFeedbackText() != null && !o.getFeedbackText().trim().isEmpty()) {
                String product = (o.getItems() != null && !o.getItems().isEmpty()) ? safe(o.getItems().get(0).getProductName()) : "Product";
                reviews.add(safe(o.getCustomerName()) + " on " + product + ": " + o.getFeedbackText().trim());
            }
        }
        if (main.isEmpty()) main.add("No orders in this filter.");
        if (fresh.isEmpty()) fresh.add("No new orders.");
        if (reviews.isEmpty()) reviews.add("No reviews yet.");
        adapterMain.setItems(main);
        adapterNew.setItems(fresh);
        adapterReviews.setItems(reviews);

        List<Float> points = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        Calendar cal = Calendar.getInstance();
        for (int i = 6; i >= 0; i--) {
            Calendar c = (Calendar) cal.clone();
            c.add(Calendar.DAY_OF_MONTH, -i);
            String key = String.format(Locale.getDefault(), "%04d-%02d-%02d",
                    c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
            points.add((float) dayCounts.getOrDefault(key, 0));
            labels.add(new java.text.SimpleDateFormat("EEE", Locale.getDefault()).format(c.getTime()));
        }
        ordersTrendChart.setData(points, labels);
        ordersTrendChart.invalidate();

        String topProduct = "-";
        int topQty = 0;
        for (Map.Entry<String, Integer> e : productCounts.entrySet()) {
            if (e.getValue() > topQty) {
                topQty = e.getValue();
                topProduct = e.getKey();
            }
        }
        String topDay = "-";
        int topDayCount = 0;
        for (Map.Entry<String, Integer> e : dayCounts.entrySet()) {
            if (e.getValue() > topDayCount) {
                topDayCount = e.getValue();
                topDay = e.getKey();
            }
        }
        tvTrendSummary.setText("Most ordered product: " + topProduct + " (" + topQty + ")\nPeak order day: " + topDay + " (" + topDayCount + ")");
    }

    private String safe(String s) { return s == null ? "" : s; }

    private long parseOrderTimestamp(String createdAt) {
        return TimestampParser.parseToMillis(createdAt);
    }

    private String formatDay(String createdAt) {
        long ts = parseOrderTimestamp(createdAt);
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(ts);
        return String.format(Locale.getDefault(), "%04d-%02d-%02d",
                c.get(java.util.Calendar.YEAR), c.get(java.util.Calendar.MONTH) + 1, c.get(java.util.Calendar.DAY_OF_MONTH));
    }
}

