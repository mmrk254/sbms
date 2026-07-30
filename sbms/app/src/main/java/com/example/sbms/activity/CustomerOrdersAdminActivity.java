package com.example.sbms.activity;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.sbms.R;
import com.example.sbms.api.ApiClient;
import com.example.sbms.api.ApiService;
import com.example.sbms.model.CustomerOrder;
import com.example.sbms.model.CustomerOrderShippingStatusRequest;
import com.example.sbms.utils.TimestampParser;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class CustomerOrdersAdminActivity extends AppCompatActivity {

    private ApiService apiService;
    private Long businessId;

    private Toolbar toolbar;
    private RecyclerView recyclerView;
    private ProgressBar progressBar;
    private TextView tvEmpty;
    private Button btnClearOrdersLocal;
    private long localClearCutoff = 0L;

    private final List<CustomerOrder> orders = new ArrayList<>();
    private OrdersAdapter adapter;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_customer_orders_admin);

        toolbar = findViewById(R.id.toolbar);
        recyclerView = findViewById(R.id.rvOrders);
        progressBar = findViewById(R.id.progressBar);
        tvEmpty = findViewById(R.id.tvEmpty);
        btnClearOrdersLocal = findViewById(R.id.btnClearOrdersLocal);

        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Customer Orders");
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        apiService = ApiClient.getRetrofitInstance().create(ApiService.class);
        businessId = getIntent().getLongExtra("business_id", -1L);
        if (businessId == -1L) {
            Toast.makeText(this, "Business ID missing", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new OrdersAdapter();
        recyclerView.setAdapter(adapter);

        localClearCutoff = getSharedPreferences("SBMSPreferences", MODE_PRIVATE)
                .getLong("orders_overview_cleared_until_" + businessId, 0L);
        btnClearOrdersLocal.setOnClickListener(v -> new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(getString(R.string.clear_customer_orders_title))
                .setMessage(getString(R.string.clear_customer_orders_message))
                .setPositiveButton(getString(R.string.clear_all), (d, w) -> {
                    long now = System.currentTimeMillis();
                    getSharedPreferences("SBMSPreferences", MODE_PRIVATE)
                            .edit()
                            .putLong("orders_overview_cleared_until_" + businessId, now)
                            .apply();
                    localClearCutoff = now;
                    orders.clear();
                    adapter.notifyDataSetChanged();
                    tvEmpty.setVisibility(View.VISIBLE);
                    Toast.makeText(this, getString(R.string.orders_cleared_local), Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton(getString(R.string.cancel), null)
                .show());

        loadOrders();
    }

    private void loadOrders() {
        progressBar.setVisibility(View.VISIBLE);
        tvEmpty.setVisibility(View.GONE);

        apiService.getCustomerOrdersForBusiness(businessId).enqueue(new Callback<List<CustomerOrder>>() {
            @Override
            public void onResponse(Call<List<CustomerOrder>> call, Response<List<CustomerOrder>> response) {
                progressBar.setVisibility(View.GONE);
                if (response.isSuccessful() && response.body() != null) {
                    orders.clear();
                    for (CustomerOrder o : response.body()) {
                        long ts = parseOrderTimestamp(o.getCreatedAt());
                        if (ts <= 0L || ts > localClearCutoff) {
                            orders.add(o);
                        }
                    }
                    adapter.notifyDataSetChanged();

                    if (orders.isEmpty()) {
                        tvEmpty.setVisibility(View.VISIBLE);
                    }
                } else {
                    Toast.makeText(CustomerOrdersAdminActivity.this,
                            "Failed to load orders",
                            Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(Call<List<CustomerOrder>> call, Throwable t) {
                progressBar.setVisibility(View.GONE);
                Toast.makeText(CustomerOrdersAdminActivity.this,
                        "Network error: " + t.getMessage(),
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private long parseOrderTimestamp(String createdAt) {
        return TimestampParser.parseToMillis(createdAt);
    }

    private enum ActionType { CONFIRM, SHIPPING, COMPLETE, NONE }

    private class OrdersAdapter extends RecyclerView.Adapter<OrdersAdapter.VH> {

        class VH extends RecyclerView.ViewHolder {
            TextView tvOrderSummary;
            TextView tvStatuses;
            Button btnAction;
            android.widget.ImageView ivOrderProduct;

            VH(@NonNull View itemView) {
                super(itemView);
                tvOrderSummary = itemView.findViewById(R.id.tvOrderSummary);
                tvStatuses = itemView.findViewById(R.id.tvStatuses);
                btnAction = itemView.findViewById(R.id.btnAction);
                ivOrderProduct = itemView.findViewById(R.id.ivOrderProduct);
            }
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = getLayoutInflater().inflate(R.layout.item_customer_order_admin, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            CustomerOrder order = orders.get(position);

            String orderIdStr = order.getId() != null ? String.valueOf(order.getId()) : "?";
            holder.tvOrderSummary.setText("Order #" + orderIdStr + " • " + safe(order.getCustomerName()));
            String productName = "";
            String productImage = null;
            if (order.getItems() != null && !order.getItems().isEmpty()) {
                productName = safe(order.getItems().get(0).getProductName());
                productImage = order.getItems().get(0).getProductImagePath();
            }
            if (productImage != null && !productImage.isEmpty()) {
                Glide.with(CustomerOrdersAdminActivity.this)
                        .load(productImage)
                        .placeholder(R.drawable.ic_product_placeholder)
                        .error(R.drawable.ic_product_placeholder)
                        .into(holder.ivOrderProduct);
            } else {
                holder.ivOrderProduct.setImageResource(R.drawable.ic_product_placeholder);
            }

            holder.tvStatuses.setText(
                    "Payment: " + safe(order.getPaymentMethod()) + " (" + safe(order.getPaymentStatus()) + ")\n" +
                            "Product: " + productName + "\n" +
                            "Delivery: " + safe(order.getDeliveryType()) + "\n" +
                            "Status: " + safe(order.getOrderStatus()) + "\n" +
                            "Total: " + (order.getTotalAmountKes() != null ? order.getTotalAmountKes() : 0) + " KES" +
                            (order.getFeedbackText() != null && !order.getFeedbackText().trim().isEmpty()
                                    ? "\nReview: " + order.getFeedbackText().trim()
                                    : "")
            );

            ActionType action = getNextAction(order);
            String actionLabel = getActionLabel(order, action);
            boolean enabled = action != ActionType.NONE;

            // If Mpesa payment isn't PAID yet, disable CONFIRM.
            if (action == ActionType.CONFIRM && "Mpesa".equalsIgnoreCase(order.getPaymentMethod())
                    && !"PAID".equalsIgnoreCase(order.getPaymentStatus())) {
                enabled = false;
                actionLabel = "Payment verification in progress";
            }

            final boolean enabledFinal = enabled;
            final String actionLabelFinal = actionLabel;

            holder.btnAction.setEnabled(enabledFinal);
            holder.btnAction.setText(actionLabelFinal);

            holder.btnAction.setOnClickListener(v -> {
                if (!enabledFinal) return;
                handleAction(order, action);
            });
        }

        private void handleAction(CustomerOrder order, ActionType action) {
            if (order.getId() == null) return;

            progressBar.setVisibility(View.VISIBLE);
            btnDisableAll(true);

            if (action == ActionType.CONFIRM) {
                apiService.adminConfirmOrder(order.getId()).enqueue(new Callback<CustomerOrder>() {
                    @Override
                    public void onResponse(Call<CustomerOrder> call, Response<CustomerOrder> response) {
                        progressBar.setVisibility(View.GONE);
                        btnDisableAll(false);
                        if (response.isSuccessful()) {
                            Toast.makeText(CustomerOrdersAdminActivity.this, "Order confirmed", Toast.LENGTH_SHORT).show();
                            loadOrders();
                        } else {
                            Toast.makeText(CustomerOrdersAdminActivity.this, "Confirm failed", Toast.LENGTH_LONG).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<CustomerOrder> call, Throwable t) {
                        progressBar.setVisibility(View.GONE);
                        btnDisableAll(false);
                        Toast.makeText(CustomerOrdersAdminActivity.this,
                                "Network error: " + t.getMessage(),
                                Toast.LENGTH_LONG).show();
                    }
                });
            } else if (action == ActionType.SHIPPING) {
                CustomerOrderShippingStatusRequest req = new CustomerOrderShippingStatusRequest();
                if ("DELIVERY".equalsIgnoreCase(order.getDeliveryType())) {
                    req.setShippingStatus("DISPATCHED");
                } else {
                    req.setShippingStatus("READY_FOR_PICKUP");
                }

                apiService.adminUpdateShipping(order.getId(), req).enqueue(new Callback<CustomerOrder>() {
                    @Override
                    public void onResponse(Call<CustomerOrder> call, Response<CustomerOrder> response) {
                        progressBar.setVisibility(View.GONE);
                        btnDisableAll(false);
                        if (response.isSuccessful()) {
                            Toast.makeText(CustomerOrdersAdminActivity.this, "Shipping updated", Toast.LENGTH_SHORT).show();
                            loadOrders();
                        } else {
                            Toast.makeText(CustomerOrdersAdminActivity.this, "Shipping update failed", Toast.LENGTH_LONG).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<CustomerOrder> call, Throwable t) {
                        progressBar.setVisibility(View.GONE);
                        btnDisableAll(false);
                        Toast.makeText(CustomerOrdersAdminActivity.this,
                                "Network error: " + t.getMessage(),
                                Toast.LENGTH_LONG).show();
                    }
                });
            } else if (action == ActionType.COMPLETE) {
                apiService.adminCompleteOrder(order.getId()).enqueue(new Callback<CustomerOrder>() {
                    @Override
                    public void onResponse(Call<CustomerOrder> call, Response<CustomerOrder> response) {
                        progressBar.setVisibility(View.GONE);
                        btnDisableAll(false);
                        if (response.isSuccessful()) {
                            Toast.makeText(CustomerOrdersAdminActivity.this, "Order completed", Toast.LENGTH_SHORT).show();
                            loadOrders();
                        } else {
                            Toast.makeText(CustomerOrdersAdminActivity.this, "Completion failed", Toast.LENGTH_LONG).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<CustomerOrder> call, Throwable t) {
                        progressBar.setVisibility(View.GONE);
                        btnDisableAll(false);
                        Toast.makeText(CustomerOrdersAdminActivity.this,
                                "Network error: " + t.getMessage(),
                                Toast.LENGTH_LONG).show();
                    }
                });
            }
        }

        private void btnDisableAll(boolean disable) {
            // No global reference to buttons; keep it simple (re-load is enough).
        }

        private ActionType getNextAction(CustomerOrder order) {
            String status = safe(order.getOrderStatus());
            if ("PLACED".equalsIgnoreCase(status)) return ActionType.CONFIRM;
            if ("CONFIRMED".equalsIgnoreCase(status)) return ActionType.SHIPPING;
            if ("DISPATCHED".equalsIgnoreCase(status) || "READY_FOR_PICKUP".equalsIgnoreCase(status)) return ActionType.COMPLETE;
            return ActionType.NONE;
        }

        private String getActionLabel(CustomerOrder order, ActionType action) {
            if (action == ActionType.CONFIRM) return "Confirm Order";
            if (action == ActionType.SHIPPING) {
                return "DELIVERY".equalsIgnoreCase(order.getDeliveryType()) ? "Dispatch Order" : "Ready for Pickup";
            }
            if (action == ActionType.COMPLETE) return "Complete Order";
            return "Completed";
        }

        private String safe(String s) {
            return s == null ? "" : s;
        }

        @Override
        public int getItemCount() {
            return orders.size();
        }
    }
}

