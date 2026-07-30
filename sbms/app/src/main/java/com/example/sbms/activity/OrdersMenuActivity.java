package com.example.sbms.activity;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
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
import com.example.sbms.utils.TimestampParser;

import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class OrdersMenuActivity extends AppCompatActivity {

    private ApiService apiService;
    private long businessId;
    private TextView tvBadgeNew;
    private TextView tvBadgePending;
    private TextView tvBadgeCompleted;
    private Button btnOrdersOverview;
    private Button btnCustomerOrders;
    private Button btnClearOrdersLocal;
    private RecyclerView rvOrdersReviews;
    private SimpleListAdapter reviewsAdapter;
    private long localClearCutoff = 0L;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_orders_menu);

        businessId = getIntent().getLongExtra("business_id", -1L);
        apiService = ApiClient.getRetrofitInstance().create(ApiService.class);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("Orders");
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        tvBadgeNew = findViewById(R.id.tvBadgeNew);
        tvBadgePending = findViewById(R.id.tvBadgePending);
        tvBadgeCompleted = findViewById(R.id.tvBadgeCompleted);
        btnOrdersOverview = findViewById(R.id.btnOrdersOverview);
        btnCustomerOrders = findViewById(R.id.btnCustomerOrders);
        btnClearOrdersLocal = findViewById(R.id.btnClearOrdersLocal);
        rvOrdersReviews = findViewById(R.id.rvOrdersReviews);
        rvOrdersReviews.setLayoutManager(new LinearLayoutManager(this));
        reviewsAdapter = new SimpleListAdapter();
        rvOrdersReviews.setAdapter(reviewsAdapter);
        localClearCutoff = getSharedPreferences("SBMSPreferences", MODE_PRIVATE)
                .getLong("orders_overview_cleared_until_" + businessId, 0L);

        btnOrdersOverview.setOnClickListener(v -> {
            Intent i = new Intent(this, OrdersOverviewActivity.class);
            i.putExtra("business_id", businessId);
            startActivity(i);
        });

        btnCustomerOrders.setOnClickListener(v -> {
            Intent i = new Intent(this, CustomerOrdersAdminActivity.class);
            i.putExtra("business_id", businessId);
            startActivity(i);
        });

        btnClearOrdersLocal.setOnClickListener(v -> new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(getString(R.string.clear_orders_title))
                .setMessage(getString(R.string.clear_orders_message))
                .setPositiveButton(getString(R.string.clear_all), (d, w) -> {
                    long now = System.currentTimeMillis();
                    getSharedPreferences("SBMSPreferences", MODE_PRIVATE)
                            .edit()
                            .putLong("orders_overview_cleared_until_" + businessId, now)
                            .apply();
                    localClearCutoff = now;
                    tvBadgeNew.setText("New: 0");
                    tvBadgePending.setText("Pending: 0");
                    tvBadgeCompleted.setText("Completed: 0");
                    btnOrdersOverview.setText("Orders Overview (0)");
                    btnCustomerOrders.setText("Customer Orders (0)");
                    java.util.List<String> empty = new java.util.ArrayList<>();
                    empty.add(getString(R.string.no_reviews));
                    reviewsAdapter.setItems(empty);
                    Toast.makeText(this, getString(R.string.orders_cleared_local), Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton(getString(R.string.cancel), null)
                .show());

        loadBadges();
    }

    @Override
    protected void onResume() {
        super.onResume();
        localClearCutoff = getSharedPreferences("SBMSPreferences", MODE_PRIVATE)
                .getLong("orders_overview_cleared_until_" + businessId, 0L);
        loadBadges();
    }

    private void loadBadges() {
        if (businessId <= 0) return;
        apiService.getCustomerOrdersForBusiness(businessId).enqueue(new Callback<List<CustomerOrder>>() {
            @Override
            public void onResponse(Call<List<CustomerOrder>> call, Response<List<CustomerOrder>> response) {
                if (!response.isSuccessful() || response.body() == null) {
                    tvBadgeNew.setText("New: -");
                    tvBadgePending.setText("Pending: -");
                    tvBadgeCompleted.setText("Completed: -");
                    return;
                }
                int newCount = 0;
                int pendingDelivery = 0;
                int completed = 0;
                int total = 0;
                java.util.List<String> reviews = new java.util.ArrayList<>();
                for (CustomerOrder o : response.body()) {
                    long ts = parseOrderTimestamp(o.getCreatedAt());
                    if (ts > 0L && ts <= localClearCutoff) continue;
                    total++;
                    String st = o.getOrderStatus() == null ? "" : o.getOrderStatus().toUpperCase(Locale.ROOT);
                    if ("PLACED".equals(st)) newCount++;
                    else if ("CONFIRMED".equals(st) || "DISPATCHED".equals(st) || "READY_FOR_PICKUP".equals(st)) pendingDelivery++;
                    else if ("COMPLETED".equals(st)) completed++;
                    if (o.getFeedbackText() != null && !o.getFeedbackText().trim().isEmpty()) {
                        reviews.add((o.getCustomerName() == null ? "Customer" : o.getCustomerName())
                                + ": " + o.getFeedbackText().trim());
                    }
                }
                tvBadgeNew.setText("New: " + newCount);
                tvBadgePending.setText("Pending: " + pendingDelivery);
                tvBadgeCompleted.setText("Completed: " + completed);
                btnOrdersOverview.setText("Orders Overview (" + newCount + ")");
                btnCustomerOrders.setText("Customer Orders (" + total + ")");
                if (reviews.isEmpty()) reviews.add(getString(R.string.no_reviews));
                reviewsAdapter.setItems(reviews);
            }

            @Override
            public void onFailure(Call<List<CustomerOrder>> call, Throwable t) {
                tvBadgeNew.setText("New: -");
                tvBadgePending.setText("Pending: -");
                tvBadgeCompleted.setText("Completed: -");
            }
        });
    }

    private long parseOrderTimestamp(String createdAt) {
        return TimestampParser.parseToMillis(createdAt);
    }
}

