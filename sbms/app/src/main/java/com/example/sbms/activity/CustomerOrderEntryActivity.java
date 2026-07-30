package com.example.sbms.activity;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresPermission;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.bumptech.glide.Glide;
import com.example.sbms.R;
import com.example.sbms.api.ApiClient;
import com.example.sbms.api.ApiService;
import com.example.sbms.model.CustomerOrder;
import com.example.sbms.model.CustomerOrderCreateRequest;
import com.example.sbms.model.CustomerOrderItemRequest;
import com.example.sbms.model.CustomerOrderPaymentPaidRequest;
import com.example.sbms.model.Product;
import com.example.sbms.model.CustomerOrderShippingStatusRequest;

import com.google.gson.Gson;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;

public class CustomerOrderEntryActivity extends AppCompatActivity {

    private ApiService apiService;

    private Long businessId;
    private Long productId;
    private Product product;

    private ImageView ivProductImage;
    private TextView tvProductName, tvProductPrice, tvProductStock;
    private EditText etQuantity, etCustomerName, etCustomerPhone, etDeliveryAddress;
    private RadioGroup rgDelivery, rgPayment;
    private RadioButton rbDelivery, rbPickup, rbMpesa, rbCash;
    private Button btnPlaceOrder;
    private ProgressBar progressBar;

    // Polling config for STK status
    private static final long STK_POLL_INTERVAL_MS = 2500; // 2.5s
    private static final long STK_POLL_TIMEOUT_MS = 180_000; // 180s

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_customer_order_entry);

        initViews();
        setupToolbar();
        apiService = ApiClient.getRetrofitInstance().create(ApiService.class);

        parseIntentData();
        if (businessId == null || productId == null) {
            Toast.makeText(this, "Invalid order link", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        loadProductDetails();
    }

    private void initViews() {
        Toolbar toolbar = findViewById(R.id.toolbar);
        // (toolbar set in setupToolbar)

        ivProductImage = findViewById(R.id.ivProductImage);
        tvProductName = findViewById(R.id.tvProductName);
        tvProductPrice = findViewById(R.id.tvProductPrice);
        tvProductStock = findViewById(R.id.tvProductStock);

        etQuantity = findViewById(R.id.etQuantity);
        etCustomerName = findViewById(R.id.etCustomerName);
        etCustomerPhone = findViewById(R.id.etCustomerPhone);
        etDeliveryAddress = findViewById(R.id.etDeliveryAddress);

        rgDelivery = findViewById(R.id.rgDelivery);
        rgPayment = findViewById(R.id.rgPayment);
        rbDelivery = findViewById(R.id.rbDelivery);
        rbPickup = findViewById(R.id.rbPickup);
        rbMpesa = findViewById(R.id.rbMpesa);
        rbCash = findViewById(R.id.rbCash);
        rgDelivery.setOnCheckedChangeListener((group, checkedId) -> {
            boolean isDelivery = checkedId == R.id.rbDelivery;
            etDeliveryAddress.setVisibility(isDelivery ? View.VISIBLE : View.GONE);
        });

        btnPlaceOrder = findViewById(R.id.btnPlaceOrder);
        progressBar = findViewById(R.id.progressBar);
    }

    private void setupToolbar() {
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Place Customer Order");
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());
    }

    private void parseIntentData() {
        // Deep link: sbms://order?businessId=...&productId=...
        Uri data = getIntent().getData();
        if (data != null) {
            businessId = getLongQueryParam(data, "businessId");
            productId = getLongQueryParam(data, "productId");
            if (productId == null) {
                // Support multi-id style links by taking the first ID for now.
                String ids = data.getQueryParameter("productIds");
                if (ids != null && !ids.trim().isEmpty()) {
                    String first = ids.split(",")[0].trim();
                    try { productId = Long.parseLong(first); } catch (Exception ignored) {}
                }
            }
        }

        // Fallback to extras if deep link parsing isn't used.
        if (businessId == null) businessId = getIntent().getLongExtra("business_id", -1L);
        if (businessId != null && businessId == -1L) businessId = null;

        if (productId == null) productId = getIntent().getLongExtra("product_id", -1L);
        if (productId != null && productId == -1L) productId = null;
    }

    private @Nullable Long getLongQueryParam(@NonNull Uri uri, @NonNull String key) {
        String val = uri.getQueryParameter(key);
        if (TextUtils.isEmpty(val)) return null;
        try {
            return Long.parseLong(val);
        } catch (Exception e) {
            return null;
        }
    }

    private void loadProductDetails() {
        progressBar.setVisibility(View.VISIBLE);
        Call<Product> call = apiService.getProductById(productId, businessId);
        call.enqueue(new Callback<Product>() {
            @Override
            public void onResponse(Call<Product> call, Response<Product> response) {
                progressBar.setVisibility(View.GONE);
                if (response.isSuccessful() && response.body() != null) {
                    product = response.body();
                    displayProduct(product);
                    setupPlaceOrderButton();
                } else {
                    Toast.makeText(CustomerOrderEntryActivity.this, "Product not found", Toast.LENGTH_SHORT).show();
                    finish();
                }
            }

            @Override
            public void onFailure(Call<Product> call, Throwable t) {
                progressBar.setVisibility(View.GONE);
                Toast.makeText(CustomerOrderEntryActivity.this, "Error loading product: " + t.getMessage(), Toast.LENGTH_LONG).show();
                finish();
            }
        });
    }

    private void displayProduct(Product p) {
        tvProductName.setText(p.getName());
        if (p.getPrice() != null) {
            tvProductPrice.setText("KSh " + p.getPrice().toPlainString());
        } else {
            tvProductPrice.setText("KSh 0.00");
        }

        if (p.getStock() != null) {
            tvProductStock.setText("Stock: " + p.getStock());
        } else {
            tvProductStock.setText("Stock: 0");
        }

        if (p.getImagePath() != null && !p.getImagePath().isEmpty()) {
            Glide.with(this)
                    .load(p.getImagePath())
                    .placeholder(R.drawable.ic_product_placeholder)
                    .error(R.drawable.ic_product_placeholder)
                    .into(ivProductImage);
            ivProductImage.setOnClickListener(v -> showImagePreview(p.getImagePath(), p.getName()));
        } else {
            ivProductImage.setImageResource(R.drawable.ic_product_placeholder);
            ivProductImage.setOnClickListener(null);
        }
    }

    private void showImagePreview(String imageUrl, String productName) {
        ImageView preview = new ImageView(this);
        preview.setAdjustViewBounds(true);
        preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        Glide.with(this)
                .load(imageUrl)
                .placeholder(R.drawable.ic_product_placeholder)
                .error(R.drawable.ic_product_placeholder)
                .into(preview);
        new AlertDialog.Builder(this)
                .setTitle(productName == null ? "Product image" : productName)
                .setView(preview)
                .setPositiveButton("Close", null)
                .show();
    }

    private void setupPlaceOrderButton() {
        btnPlaceOrder.setOnClickListener(v -> {
            if (product == null) return;

            String qtyStr = etQuantity.getText().toString().trim();
            String customerName = etCustomerName.getText().toString().trim();
            String customerPhone = etCustomerPhone.getText().toString().trim();

            if (TextUtils.isEmpty(qtyStr)) {
                etQuantity.setError("Quantity required");
                return;
            }
            int qty;
            try {
                qty = Integer.parseInt(qtyStr);
            } catch (Exception e) {
                etQuantity.setError("Invalid quantity");
                return;
            }
            if (qty <= 0) {
                etQuantity.setError("Quantity must be > 0");
                return;
            }
            if (product.getStock() != null && qty > product.getStock()) {
                etQuantity.setError("Exceeds stock");
                return;
            }

            if (TextUtils.isEmpty(customerName)) {
                etCustomerName.setError("Name required");
                return;
            }
            if (TextUtils.isEmpty(customerPhone)) {
                etCustomerPhone.setError("Phone required");
                return;
            }

            String deliveryType = rbPickup.isChecked() ? "PICKUP" : "DELIVERY";
            String paymentMethod = rbMpesa.isChecked() ? "Mpesa" : "Cash";
            String deliveryAddress = null;
            if ("DELIVERY".equalsIgnoreCase(deliveryType)) {
                deliveryAddress = etDeliveryAddress.getText().toString().trim();
                if (TextUtils.isEmpty(deliveryAddress)) {
                    etDeliveryAddress.setError("Delivery address required");
                    return;
                }
            }

            BigDecimal unitPrice = product.getPrice() != null ? product.getPrice() : BigDecimal.ZERO;
            BigDecimal total = unitPrice.multiply(new BigDecimal(qty));

            CustomerOrderCreateRequest req = new CustomerOrderCreateRequest();
            req.setBusinessId(businessId);
            req.setCustomerName(customerName);
            req.setCustomerPhone(customerPhone);
            req.setDeliveryType(deliveryType);
            req.setDeliveryAddress(deliveryAddress);
            req.setPaymentMethod(paymentMethod);

            CustomerOrderItemRequest item = new CustomerOrderItemRequest();
            item.setProductId(product.getId());
            item.setQuantity(qty);
            req.setItems(Collections.singletonList(item));

            btnPlaceOrder.setEnabled(false);
            btnPlaceOrder.setText("Placing...");
            progressBar.setVisibility(View.VISIBLE);

            apiService.createCustomerOrder(req).enqueue(new Callback<CustomerOrder>() {
                @Override
                public void onResponse(Call<CustomerOrder> call, Response<CustomerOrder> response) {
                    progressBar.setVisibility(View.GONE);
                    btnPlaceOrder.setEnabled(true);
                    btnPlaceOrder.setText("Place Order");

                    if (response.isSuccessful() && response.body() != null) {
                        CustomerOrder created = response.body();
                        Toast.makeText(CustomerOrderEntryActivity.this,
                                "Order placed. ID: " + created.getId(),
                                Toast.LENGTH_LONG).show();

                        if ("Mpesa".equalsIgnoreCase(paymentMethod)) {
                            if (!isValidMsisdn(customerPhone)) {
                                Toast.makeText(CustomerOrderEntryActivity.this,
                                        "Use phone format 2547XXXXXXXX",
                                        Toast.LENGTH_LONG).show();
                                return;
                            }

                            startMpesaFlow(created.getId(), product, customerName, qty, total, customerPhone);
                        } else {
                            finish();
                        }
                    } else {
                        String serverMsg = extractServerError(response.errorBody());
                        Toast.makeText(CustomerOrderEntryActivity.this,
                                serverMsg != null ? serverMsg : "Could not place order. Please check your internet and try again.",
                                Toast.LENGTH_LONG).show();
                    }
                }

                @Override
                public void onFailure(Call<CustomerOrder> call, Throwable t) {
                    progressBar.setVisibility(View.GONE);
                    btnPlaceOrder.setEnabled(true);
                    btnPlaceOrder.setText("Place Order");
                    Toast.makeText(CustomerOrderEntryActivity.this,
                            "Could not connect right now. Please try again.",
                            Toast.LENGTH_LONG).show();
                }
            });
        });
    }

    private String extractServerError(ResponseBody body) {
        if (body == null) return null;
        try {
            String raw = body.string();
            if (raw == null || raw.trim().isEmpty()) return null;
            if (raw.startsWith("{") && raw.contains("error")) {
                java.util.Map<?, ?> map = new Gson().fromJson(raw, java.util.Map.class);
                Object err = map != null ? map.get("error") : null;
                return err != null ? err.toString() : null;
            }
            return null;
        } catch (IOException ignored) {
            return null;
        }
    }

    private void startMpesaFlow(Long orderId,
                                  Product p,
                                  String customerName,
                                  int qty,
                                  BigDecimal total,
                                  String phone) {
        if (orderId == null) return;

        // 1) Create STK Push request
        StkPushBody body = new StkPushBody();
        body.amount = total.intValue(); // STK expects integer amount
        body.phone = phone;
        body.accountRef = p.getName();
        body.description = "Customer order: " + p.getName() + " x " + qty;
        body.businessId = businessId;
        body.orderId = orderId;

        AlertDialog waiting = new AlertDialog.Builder(this)
                .setCancelable(false)
                .setMessage("Sending M-Pesa prompt to " + phone + "...")
                .create();
        waiting.show();

        Retrofit retrofit = ApiClient.getRetrofitInstance();
        MpesaService mpesaService = retrofit.create(MpesaService.class);

        mpesaService.initiateStk(body).enqueue(new Callback<StkPushInitResponse>() {
            @Override
            public void onResponse(Call<StkPushInitResponse> call, Response<StkPushInitResponse> response) {
                if (!response.isSuccessful() || response.body() == null) {
                    waiting.dismiss();
                    Toast.makeText(CustomerOrderEntryActivity.this,
                            "Failed to start M-Pesa",
                            Toast.LENGTH_LONG).show();
                    return;
                }

                StkPushInitResponse init = response.body();
                String checkoutId = init.checkoutRequestId;
                if (TextUtils.isEmpty(checkoutId)) {
                    waiting.dismiss();
                    Toast.makeText(CustomerOrderEntryActivity.this,
                            "No checkoutRequestId returned",
                            Toast.LENGTH_LONG).show();
                    return;
                }

                pollStkStatus(checkoutId, new PollListener() {
                    final long startedAt = System.currentTimeMillis();
                    boolean cancelled = false;

                    @Override
                    public boolean isTimedOut() {
                        return System.currentTimeMillis() - startedAt > STK_POLL_TIMEOUT_MS || cancelled;
                    }

                    @Override
                    public void onCancel() {
                        cancelled = true;
                    }

                    @Override
                    public void onPending(String msg) {
                        waiting.setMessage(msg);
                    }

                    @Override
                    public void onSuccess(StkPushStatusResponse status) {
                        waiting.dismiss();
                        String receipt = status != null ? status.receipt : null;

                        CustomerOrderPaymentPaidRequest paidReq = new CustomerOrderPaymentPaidRequest();
                        paidReq.setReferenceNumber(receipt);

                        apiService.markMpesaPaid(orderId, paidReq).enqueue(new Callback<CustomerOrder>() {
                            @Override
                            public void onResponse(Call<CustomerOrder> call, Response<CustomerOrder> response) {
                                Toast.makeText(CustomerOrderEntryActivity.this,
                                        "M-Pesa payment confirmed",
                                        Toast.LENGTH_LONG).show();
                                openReceipt(p, customerName, qty, total, "M-Pesa");
                                finish();
                            }

                            @Override
                            public void onFailure(Call<CustomerOrder> call, Throwable t) {
                                Toast.makeText(CustomerOrderEntryActivity.this,
                                        "Paid, but failed to sync order: " + t.getMessage(),
                                        Toast.LENGTH_LONG).show();
                                finish();
                            }
                        });
                    }

                    @Override
                    public void onFailure(StkPushStatusResponse status) {
                        waiting.dismiss();
                        String reason = status != null ? status.resultDesc : "Payment verification still in progress";
                        Toast.makeText(CustomerOrderEntryActivity.this,
                                "M-Pesa update: " + reason,
                                Toast.LENGTH_LONG).show();
                        // Keep order and allow backend callback reconciliation.
                        finish();
                    }
                }, waiting);
            }

            @Override
            public void onFailure(Call<StkPushInitResponse> call, Throwable t) {
                waiting.dismiss();
                Toast.makeText(CustomerOrderEntryActivity.this,
                        "Network error: " + t.getMessage(),
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private void pollStkStatus(String checkoutRequestId, PollListener listener, AlertDialog waitingDialog) {
        Handler h = new Handler(Looper.getMainLooper());

        Runnable[] task = new Runnable[1];
        task[0] = () -> {
            if (listener.isTimedOut()) {
                listener.onFailure(null);
                return;
            }

            MpesaService mpesaService = ApiClient.getRetrofitInstance().create(MpesaService.class);
            mpesaService.queryStkStatus(checkoutRequestId).enqueue(new Callback<StkPushStatusResponse>() {
                @Override
                public void onResponse(Call<StkPushStatusResponse> call, Response<StkPushStatusResponse> response) {
                    if (!response.isSuccessful() || response.body() == null) {
                        listener.onPending("Waiting for customer to confirm on phone...");
                        h.postDelayed(task[0], STK_POLL_INTERVAL_MS);
                        return;
                    }

                    StkPushStatusResponse s = response.body();
                    if ("SUCCESS".equalsIgnoreCase(s.status) || (s.resultCode != null && s.resultCode == 0)) {
                        listener.onSuccess(s);
                    } else if ("FAILED".equalsIgnoreCase(s.status)
                            || "CANCELLED".equalsIgnoreCase(s.status)
                            || "TIMEOUT".equalsIgnoreCase(s.status)
                            || "INSUFFICIENT_BALANCE".equalsIgnoreCase(s.status)
                            || (s.resultCode != null && s.resultCode != 0 && s.resultCode != -1)) {
                        listener.onFailure(s);
                    } else {
                        listener.onPending("Waiting for customer to confirm on phone...");
                        h.postDelayed(task[0], STK_POLL_INTERVAL_MS);
                    }
                }

                @Override
                public void onFailure(Call<StkPushStatusResponse> call, Throwable t) {
                    listener.onPending("Waiting for customer to confirm on phone...");
                    h.postDelayed(task[0], STK_POLL_INTERVAL_MS);
                }
            });
        };

        waitingDialog.setOnDismissListener(d -> listener.onCancel());
        h.postDelayed(task[0], STK_POLL_INTERVAL_MS);
    }

    private boolean isValidMsisdn(String s) {
        return !TextUtils.isEmpty(s) && s.matches("^254\\d{9}$");
    }

    private void openReceipt(Product p, String customerName, int qty, BigDecimal amountPaid, String category) {
        Intent intent = new Intent(this, ReceiptActivity.class);
        intent.putExtra("product_name", p.getName());
        intent.putExtra("customer_name", customerName);
        intent.putExtra("quantity", qty);
        intent.putExtra("amount_paid", amountPaid.toPlainString());
        intent.putExtra("category", category);
        startActivity(intent);
    }

    // ========= M-Pesa types =========
    interface MpesaService {
        @retrofit2.http.POST("payments/mpesa/stk-push")
        Call<StkPushInitResponse> initiateStk(@retrofit2.http.Body StkPushBody body);

        @retrofit2.http.GET("payments/mpesa/stk-status")
        Call<StkPushStatusResponse> queryStkStatus(@retrofit2.http.Query("checkoutRequestId") String checkoutRequestId);
    }

    static class StkPushBody {
        public Long businessId;
        public Long orderId;
        public int amount;
        public String phone;
        public String accountRef;
        public String description;
    }

    static class StkPushInitResponse {
        public String checkoutRequestId;
        public String merchantRequestId;
        public String status;
        public String errorMessage;
    }

    static class StkPushStatusResponse {
        public String status;
        public Integer resultCode;
        public String resultDesc;
        public String receipt;
        public Integer amount;
        public String phone;
    }

    interface PollListener {
        boolean isTimedOut();
        void onCancel();
        void onPending(String msg);
        void onSuccess(StkPushStatusResponse status);
        void onFailure(StkPushStatusResponse status);
    }
}

