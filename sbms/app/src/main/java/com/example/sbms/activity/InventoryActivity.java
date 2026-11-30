package com.example.sbms.activity;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.RequiresPermission;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.sbms.R;
import com.example.sbms.adapter.InventoryAdapter;
import com.example.sbms.api.ApiClient;
import com.example.sbms.api.ApiService;
import com.example.sbms.data.SalesRepository;
import com.example.sbms.model.Product;
import com.example.sbms.model.SaleRecord;
import com.example.sbms.model.SubshopMessage;
import com.example.sbms.utils.PreferencesManager;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.net.Uri;
import android.content.ContentValues;
import android.os.Environment;
import android.provider.MediaStore;

import com.google.gson.Gson;

import java.io.OutputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import okhttp3.OkHttpClient;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.Query;
import retrofit2.converter.gson.GsonConverterFactory;

public class InventoryActivity extends AppCompatActivity implements InventoryAdapter.OnSellClickListener {

    private static final String TAG = "SBMS_INVENTORY";
    private static final String NOTIFICATION_CHANNEL_ID = "sales_channel";

    private Toolbar toolbar;
    private RecyclerView recyclerView;
    private View progressBar;

    private ApiService apiService;
    private MpesaService mpesaService;
    private PreferencesManager prefsManager;
    private Long businessId;
    private boolean subshopSession = false;
    private long subshopEmployeeId = -1L;

    private final List<Product> allProducts = new ArrayList<>();
    private InventoryAdapter adapter;

    // Polling config for STK status
    private static final long STK_POLL_INTERVAL_MS = 2500; // 2.5s
    private static final long STK_POLL_TIMEOUT_MS = 25_000; // 25s

    // Android 13+ notification permission launcher
    private final ActivityResultLauncher<String> requestNotificationPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(),
                    granted -> {
                        if (!granted) {
                            Toast.makeText(this, "Notifications permission denied", Toast.LENGTH_SHORT).show();
                        }
                    });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_inventory);

        Log.d(TAG, "InventoryActivity onCreate");

        initViews();
        setupToolbar();
        prefsManager = new PreferencesManager(this);
        subshopSession = getIntent().getBooleanExtra("subshop_mode", false);
        subshopEmployeeId = getIntent().getLongExtra("employee_id", -1L);
        if (!subshopSession || subshopEmployeeId <= 0) {
            subshopSession = false;
            subshopEmployeeId = -1L;
        }
        setupApi();
        resolveBusinessId();
        setupRecycler();
        createNotificationChannel();
        loadProducts();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    private void initViews() {
        toolbar = findViewById(R.id.toolbar);
        recyclerView = findViewById(R.id.rv_inventory);
        progressBar = findViewById(R.id.progressBar);
    }

    private void setupToolbar() {
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Inventory");
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());
    }

    private void setupApi() {
        apiService = ApiClient.getRetrofitInstance().create(ApiService.class);

        // Use the same Retrofit instance for M-Pesa endpoints
        Retrofit retrofitForMpesa = ApiClient.getRetrofitInstance();
        mpesaService = retrofitForMpesa.create(MpesaService.class);

        // Log only (no noisy UI toast)
        String baseUrl = retrofitForMpesa.baseUrl().toString();
        Log.d(TAG, "Backend URL configured: " + baseUrl);
    }

    private void resolveBusinessId() {
        businessId = getIntent().getLongExtra("business_id", -1);
        if (businessId == -1) {
            SharedPreferences prefs = getSharedPreferences("user_prefs", MODE_PRIVATE);
            businessId = prefs.getLong("business_id", -1);
        }
        Log.d(TAG, "Business ID: " + businessId);
    }

    private void setupRecycler() {
        adapter = new InventoryAdapter(new ArrayList<>(), this);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(adapter);
    }

    private void loadProducts() {
        Log.d(TAG, "Loading products for businessId: " + businessId);
        progressBar.setVisibility(View.VISIBLE);
        Call<List<Product>> call = apiService.getAllProducts(businessId);
        call.enqueue(new Callback<List<Product>>() {
            @Override
            public void onResponse(Call<List<Product>> call, Response<List<Product>> response) {
                progressBar.setVisibility(View.GONE);
                Log.d(TAG, "Products loaded. Response code: " + response.code());
                if (response.isSuccessful() && response.body() != null) {
                    allProducts.clear();
                    allProducts.addAll(response.body());
                    Log.d(TAG, "Loaded " + allProducts.size() + " products");
                    adapter.updateSections(groupByCategory(allProducts));
                    Toast.makeText(InventoryActivity.this, "Inventory loaded successfully", Toast.LENGTH_SHORT).show();
                } else {
                    Log.e(TAG, "Failed to load products. Code: " + response.code());
                    Toast.makeText(InventoryActivity.this, "Error loading inventory", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<List<Product>> call, Throwable t) {
                progressBar.setVisibility(View.GONE);
                Log.e(TAG, "Network error loading products: " + t.getMessage(), t);
                Toast.makeText(InventoryActivity.this, "Error loading inventory", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private List<InventoryAdapter.Section> groupByCategory(@NonNull List<Product> products) {
        Map<String, List<Product>> map = new LinkedHashMap<>();
        for (Product p : products) {
            String key = TextUtils.isEmpty(p.getCategory()) ? "Uncategorized" : p.getCategory();
            if (!map.containsKey(key)) map.put(key, new ArrayList<>());
            map.get(key).add(p);
        }
        List<InventoryAdapter.Section> sections = new ArrayList<>();
        for (Map.Entry<String, List<Product>> entry : map.entrySet()) {
            sections.add(new InventoryAdapter.Section(entry.getKey(), entry.getValue()));
        }
        return sections;
    }

    @Override
    public void onSellClicked(@NonNull Product product) {
        Log.d(TAG, "Sell clicked for product: " + product.getName());
        showRecordSaleDialog(product);
    }

    @Override
    public void performSale(Product product, String customer, int qty, BigDecimal amount, String paymentMethod, boolean paid, String referenceNumber) {
        Log.d(TAG, "Performing sale: " + product.getName() + ", qty=" + qty + ", amount=" + amount + ", method=" + paymentMethod + ", paid=" + paid);

        // Generate receipt bitmap
        Bitmap receiptBitmap = generateReceiptBitmap(product, customer, qty, amount);

        // Save receipt to storage
        String receiptUri = saveReceiptBitmap(receiptBitmap);

        // Persist sale to database and sync with server
        persistSale(product, customer, qty, amount, receiptUri, paymentMethod, paid, referenceNumber);

        // Show notification if permission granted
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            sendSaleNotification(product, customer, qty, amount, receiptBitmap);
        }

        // Open receipt activity
        openReceipt(product, customer, qty, amount);

        // Reload products to update stock
        loadProducts();

        if (!subshopSession) {
            incrementOwnerNotificationBadge();
        }
    }

    private void showRecordSaleDialog(Product product) {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_record_sale, null, false);
        EditText etCustomer = view.findViewById(R.id.et_customer_name);
        EditText etQuantity = view.findViewById(R.id.et_quantity);
        EditText etAmountPaid = view.findViewById(R.id.et_amount_paid);
        android.widget.RadioGroup rgPayment = view.findViewById(R.id.rg_payment);
        android.widget.RadioButton rbCash = view.findViewById(R.id.rb_cash);
        android.widget.RadioButton rbMpesa = view.findViewById(R.id.rb_mpesa);
        TextView tvMpesaNote = view.findViewById(R.id.tv_mpesa_note);
        TextView tvProductName = view.findViewById(R.id.tv_product_name);
        TextView tvStock = view.findViewById(R.id.tv_stock_left);
        TextView tvTotalAmount = view.findViewById(R.id.tv_total_amount);
        EditText etMpesaPhone = view.findViewById(R.id.et_mpesa_phone);

        tvProductName.setText(product.getName());
        tvStock.setText("Stock: " + product.getStock());

        BigDecimal unitPrice = product.getPrice() != null ? product.getPrice() : BigDecimal.ZERO;

        // Auto-calculate total amount when quantity changes
        etQuantity.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                String qtyStr = s.toString().trim();
                if (!TextUtils.isEmpty(qtyStr)) {
                    try {
                        int qty = Integer.parseInt(qtyStr);
                        BigDecimal total = unitPrice.multiply(new BigDecimal(qty));
                        tvTotalAmount.setText("Total: KES " + total.toPlainString());

                        // For M-Pesa, auto-fill the amount
                        if (rbMpesa.isChecked()) {
                            etAmountPaid.setText(total.toPlainString());
                        }
                    } catch (NumberFormatException e) {
                        tvTotalAmount.setText("Total: KES 0.00");
                    }
                } else {
                    tvTotalAmount.setText("Total: KES 0.00");
                }
            }
        });

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Record Sale")
                .setView(view)
                .setPositiveButton("Save", null)
                .setNegativeButton("Cancel", (d, w) -> d.dismiss())
                .create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }

        dialog.setOnShowListener(dlg -> {
            Button btn = dialog.getButton(AlertDialog.BUTTON_POSITIVE);

            rgPayment.setOnCheckedChangeListener((g, id) -> {
                boolean isMpesa = id == R.id.rb_mpesa;
                Log.d(TAG, "Payment method changed: " + (isMpesa ? "MPESA" : "CASH"));
                tvMpesaNote.setVisibility(isMpesa ? View.VISIBLE : View.GONE);
                if (etMpesaPhone != null) {
                    etMpesaPhone.setVisibility(isMpesa ? View.VISIBLE : View.GONE);
                }

                // For M-Pesa, disable manual amount entry and auto-fill from quantity
                if (isMpesa) {
                    etAmountPaid.setEnabled(false);
                    String qtyStr = etQuantity.getText().toString().trim();
                    if (!TextUtils.isEmpty(qtyStr)) {
                        try {
                            int qty = Integer.parseInt(qtyStr);
                            BigDecimal total = unitPrice.multiply(new BigDecimal(qty));
                            etAmountPaid.setText(total.toPlainString());
                        } catch (NumberFormatException e) {
                            etAmountPaid.setText("");
                        }
                    }
                } else {
                    // For Cash, enable manual amount entry
                    etAmountPaid.setEnabled(true);
                }
            });

            btn.setOnClickListener(v -> {
                String customer = etCustomer.getText().toString().trim();
                String qtyStr = etQuantity.getText().toString().trim();

                if (TextUtils.isEmpty(customer)) { etCustomer.setError("Required"); return; }
                if (TextUtils.isEmpty(qtyStr)) { etQuantity.setError("Required"); return; }

                int qty;
                try { qty = Integer.parseInt(qtyStr); } catch (Exception e) { etQuantity.setError("Invalid"); return; }
                if (qty <= 0) { etQuantity.setError("Must be > 0"); return; }
                if (product.getStock() != null && qty > product.getStock()) { etQuantity.setError("Exceeds stock"); return; }

                BigDecimal amount = unitPrice.multiply(new BigDecimal(qty));

                String paymentMethod = rbMpesa.isChecked() ? "Mpesa" : "Cash";
                Log.d(TAG, "Save clicked. Method: " + paymentMethod + ", Amount: " + amount);

                if ("Mpesa".equals(paymentMethod)) {
                    String phone = etMpesaPhone != null ? etMpesaPhone.getText().toString().trim() : "";
                    Log.d(TAG, "MPESA payment initiated. Phone: " + phone);

                    if (!isValidMsisdn(phone)) {
                        Log.e(TAG, "Invalid phone number format: " + phone);
                        if (etMpesaPhone != null) etMpesaPhone.setError("Use format 2547XXXXXXXX");
                        Toast.makeText(this, "Enter phone in format 2547XXXXXXXX", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    // Make captured vars final for async callbacks
                    final Product fProduct = product;
                    final String fCustomer = customer;
                    final int fQty = qty;
                    final BigDecimal fAmount = amount;
                    final AlertDialog fDialog = dialog;
                    final Button fBtn = btn;

                    fBtn.setEnabled(false);
                    fBtn.setText("Processing…");

                    startMpesaFlow(fProduct, fCustomer, fQty, fAmount, phone, fDialog, fBtn);
                    return;
                }

                // CASH flow
                var ref = new Object() {
                    BigDecimal cashPaid = amount;
                };
                String amtStr = etAmountPaid.getText().toString().trim();
                if (!TextUtils.isEmpty(amtStr)) {
                    try { ref.cashPaid = new BigDecimal(amtStr); } catch (Exception e) { etAmountPaid.setError("Invalid"); return; }
                    if (ref.cashPaid.compareTo(BigDecimal.ZERO) < 0) { etAmountPaid.setError("Must be ≥ 0"); return; }
                }

                new AlertDialog.Builder(InventoryActivity.this)
                        .setTitle("Confirm Payment")
                        .setMessage("Mark as PAID? Amount KES " + ref.cashPaid.toPlainString())
                        .setPositiveButton("Paid", (d2, w2) -> {
                            InventoryActivity.this.performSale(product, customer, qty, ref.cashPaid, paymentMethod, true, null);
                            dialog.dismiss();
                        })
                        .setNegativeButton("Not Paid", (d2, w2) ->
                                Toast.makeText(InventoryActivity.this, "Sale not recorded", Toast.LENGTH_SHORT).show()
                        )
                        .show();
            });
        });

        dialog.show();
    }

    private void startMpesaFlow(Product product, String customer, int qty, BigDecimal amount,
                                String phone, AlertDialog parentDialog, Button saveBtn) {

        Log.d(TAG, "=== STARTING MPESA FLOW ===");
        Log.d(TAG, "Product: " + product.getName());
        Log.d(TAG, "Customer: " + customer);
        Log.d(TAG, "Quantity: " + qty);
        Log.d(TAG, "Amount: KES " + amount);
        Log.d(TAG, "Phone: " + phone);
        Log.d(TAG, "Business ID: " + businessId);

        // 1) Initiate STK Push
        StkPushBody body = new StkPushBody();
        body.amount = amount.intValue(); // STK expects integer KES
        body.phone = phone;
        body.accountRef = product.getName();
        body.description = "Purchase of " + qty + " x " + product.getName();
        body.businessId = businessId;
        body.productId = product.getId();
        body.quantity = qty;
        body.customerName = customer;
        body.category = product.getCategory();
        if (subshopSession && subshopEmployeeId > 0) {
            body.employeeId = subshopEmployeeId;
        }

        Log.d(TAG, "STK Push Request Body: " + new Gson().toJson(body));

        AlertDialog waiting = new AlertDialog.Builder(this)
                .setCancelable(false)
                .setMessage("Sending M-Pesa STK prompt to " + phone + "…")
                .setNegativeButton("Cancel", (d, w) -> {
                    Log.d(TAG, "User cancelled MPESA flow");
                })
                .create();
        waiting.show();

        Log.d(TAG, "Calling mpesaService.initiateStk()...");
        mpesaService.initiateStk(body).enqueue(new Callback<StkPushInitResponse>() {
            @Override
            public void onResponse(Call<StkPushInitResponse> call, Response<StkPushInitResponse> response) {
                Log.d(TAG, "STK Push Response received. Code: " + response.code());

                if (!response.isSuccessful() || response.body() == null) {
                    waiting.dismiss();
                    saveBtn.setEnabled(true);
                    saveBtn.setText("Save");

                    String errorMsg = "Failed to start M-Pesa: " + response.code();
                    if (response.code() == 404) {
                        errorMsg = "M-Pesa endpoint not found. Please check your backend configuration.";
                        Log.e(TAG, "404 Error - MPESA endpoint not found!");
                    } else if (response.code() == 500) {
                        errorMsg = "Server error. Please check Spring Boot logs.";
                        Log.e(TAG, "500 Error - Server internal error!");
                    }

                    try {
                        String errorBody = response.errorBody() != null ? response.errorBody().string() : "No error body";
                        Log.e(TAG, "Error body: " + errorBody);
                    } catch (Exception e) {
                        Log.e(TAG, "Could not read error body", e);
                    }

                    Toast.makeText(InventoryActivity.this, errorMsg, Toast.LENGTH_LONG).show();
                    return;
                }

                StkPushInitResponse init = response.body();
                Log.d(TAG, "STK Push Init Response: " + new Gson().toJson(init));

                String checkoutId = init.checkoutRequestId;
                if (TextUtils.isEmpty(checkoutId)) {
                    waiting.dismiss();
                    saveBtn.setEnabled(true);
                    saveBtn.setText("Save");
                    Log.e(TAG, "No CheckoutRequestID in response!");
                    Toast.makeText(InventoryActivity.this, "No CheckoutRequestID received", Toast.LENGTH_SHORT).show();
                    return;
                }

                Log.d(TAG, "CheckoutRequestID received: " + checkoutId);
                Log.d(TAG, "Starting polling for STK status...");

                // 2) Poll for result until success/failed/timeout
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
                        Log.d(TAG, "STK polling cancelled by user");
                    }

                    @Override
                    public void onPending(String msg) {
                        Log.d(TAG, "STK status: Pending");
                        waiting.setMessage("Waiting for customer to confirm on phone…");
                    }

                    @Override
                    public void onSuccess(StkPushStatusResponse status) {
                        Log.d(TAG, "STK SUCCESS! Response: " + new Gson().toJson(status));
                        waiting.setMessage("Payment confirmed. Finalizing sale…");

                        // Successful payment → record sale as paid
                        InventoryActivity.this.performSale(product, customer, qty, amount, "Mpesa", true, status != null ? status.receipt : null);
                        Toast.makeText(InventoryActivity.this, "M-Pesa success: " + status.resultDesc, Toast.LENGTH_SHORT).show();

                        new Handler(Looper.getMainLooper()).postDelayed(() -> {
                            waiting.dismiss();
                            if (parentDialog != null && parentDialog.isShowing()) parentDialog.dismiss();
                            saveBtn.setEnabled(true);
                            saveBtn.setText("Save");
                        }, 1000);
                    }

                    @Override
                    public void onFailure(StkPushStatusResponse status) {
                        Log.e(TAG, "STK FAILED/PENDING. Response: " + (status != null ? new Gson().toJson(status) : "null"));
                        verifyMpesaSaleWasRecorded(customer, qty, amount, startedAt, recorded -> {
                            if (recorded) {
                                waiting.setMessage("Payment confirmed. Finalizing sale…");
                                Toast.makeText(InventoryActivity.this, "M-Pesa confirmed", Toast.LENGTH_SHORT).show();
                                new Handler(Looper.getMainLooper()).postDelayed(() -> {
                                    waiting.dismiss();
                                    if (parentDialog != null && parentDialog.isShowing()) parentDialog.dismiss();
                                    saveBtn.setEnabled(true);
                                    saveBtn.setText("Save");
                                }, 1000);
                            } else {
                                waiting.dismiss();
                                saveBtn.setEnabled(true);
                                saveBtn.setText("Save");
                                String reason = status != null ? status.resultDesc : "Payment verification still in progress";
                                Toast.makeText(InventoryActivity.this, "M-Pesa update: " + reason, Toast.LENGTH_LONG).show();
                            }
                        });
                    }
                }, waiting);
            }

            @Override
            public void onFailure(Call<StkPushInitResponse> call, Throwable t) {
                Log.e(TAG, "STK Push NETWORK FAILURE: " + t.getClass().getSimpleName() + " - " + t.getMessage(), t);
                waiting.dismiss();
                saveBtn.setEnabled(true);
                saveBtn.setText("Save");
                Toast.makeText(InventoryActivity.this, "Network error: " + t.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void pollStkStatus(String checkoutRequestId, PollListener listener, AlertDialog waitingDialog) {
        Handler h = new Handler(Looper.getMainLooper());

        Runnable[] task = new Runnable[1];
        task[0] = () -> {
            if (listener.isTimedOut()) {
                Log.d(TAG, "STK polling timed out");
                listener.onFailure(null);
                return;
            }

            Log.d(TAG, "Polling STK status for: " + checkoutRequestId);
            mpesaService.queryStkStatus(checkoutRequestId).enqueue(new Callback<StkPushStatusResponse>() {
                @Override
                public void onResponse(Call<StkPushStatusResponse> call, Response<StkPushStatusResponse> response) {
                    Log.d(TAG, "STK status poll response code: " + response.code());

                    if (!response.isSuccessful() || response.body() == null) {
                        Log.d(TAG, "STK status not ready yet, will retry...");
                        listener.onPending("Pending…");
                        h.postDelayed(task[0], STK_POLL_INTERVAL_MS);
                        return;
                    }

                    StkPushStatusResponse s = response.body();
                    Log.d(TAG, "STK Status: " + new Gson().toJson(s));

                    if (isMpesaSuccess(s)) {
                        Log.d(TAG, "STK marked as SUCCESS");
                        listener.onSuccess(s);
                    } else if (isMpesaTerminalFailure(s)) {
                        Log.d(TAG, "STK marked as FAILED");
                        listener.onFailure(s);
                    } else {
                        Log.d(TAG, "STK still pending, will retry...");
                        listener.onPending("Pending…");
                        h.postDelayed(task[0], STK_POLL_INTERVAL_MS);
                    }
                }

                @Override
                public void onFailure(Call<StkPushStatusResponse> call, Throwable t) {
                    Log.e(TAG, "STK status poll network error: " + t.getMessage(), t);
                    listener.onPending("Pending…");
                    h.postDelayed(task[0], STK_POLL_INTERVAL_MS);
                }
            });
        };

        waitingDialog.setOnDismissListener(d -> listener.onCancel());
        h.postDelayed(task[0], STK_POLL_INTERVAL_MS);
    }

    private boolean isValidMsisdn(String s) {
        boolean valid = !TextUtils.isEmpty(s) && s.matches("^254\\d{9}$");
        Log.d(TAG, "Phone validation: " + s + " -> " + (valid ? "VALID" : "INVALID"));
        return valid;
    }

    private boolean isMpesaSuccess(StkPushStatusResponse response) {
        if (response == null) return false;
        if (response.resultCode != null && response.resultCode == 0) return true;
        String status = response.status != null ? response.status.trim().toUpperCase() : "";
        if ("SUCCESS".equals(status) || "CONFIRMED".equals(status) || "COMPLETED".equals(status)) return true;
        String desc = response.resultDesc != null ? response.resultDesc.toLowerCase() : "";
        return !TextUtils.isEmpty(response.receipt)
                || desc.contains("confirmed")
                || desc.contains("completed")
                || desc.contains("success");
    }

    private boolean isMpesaTerminalFailure(StkPushStatusResponse response) {
        if (response == null) return false;
        String status = response.status != null ? response.status.trim().toUpperCase() : "";
        if ("FAILED".equals(status)
                || "CANCELLED".equals(status)
                || "TIMEOUT".equals(status)
                || "INSUFFICIENT_BALANCE".equals(status)) {
            return true;
        }
        String desc = response.resultDesc != null ? response.resultDesc.toLowerCase() : "";
        return desc.contains("cancelled")
                || desc.contains("insufficient")
                || desc.contains("declined")
                || desc.contains("timed out");
    }

    private void verifyMpesaSaleWasRecorded(String customer, int qty, BigDecimal amount, long startedAt, java.util.function.Consumer<Boolean> done) {
        apiService.getSalesForBusiness(businessId).enqueue(new Callback<List<SaleRecord>>() {
            @Override
            public void onResponse(Call<List<SaleRecord>> call, Response<List<SaleRecord>> response) {
                if (!response.isSuccessful() || response.body() == null) {
                    done.accept(false);
                    return;
                }
                boolean found = false;
                for (SaleRecord sale : response.body()) {
                    Long ts = sale.getTimestampMillis();
                    if (ts == null || ts < startedAt - 60_000L) continue;
                    String saleCustomer = sale.getCustomerName() == null ? "" : sale.getCustomerName().trim();
                    String targetCustomer = customer == null ? "" : customer.trim();
                    int saleQty = sale.getQuantity() == null ? 0 : sale.getQuantity();
                    double saleAmount = sale.getAmountPaidKes() == null ? 0 : sale.getAmountPaidKes();
                    if (saleQty == qty
                            && saleCustomer.equalsIgnoreCase(targetCustomer)
                            && Math.abs(saleAmount - amount.doubleValue()) < 0.01d) {
                        found = true;
                        break;
                    }
                }
                done.accept(found);
            }

            @Override
            public void onFailure(Call<List<SaleRecord>> call, Throwable t) {
                done.accept(false);
            }
        });
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    NOTIFICATION_CHANNEL_ID,
                    "Sales Notifications",
                    NotificationManager.IMPORTANCE_HIGH
            );
            channel.setDescription("Notifies when a sale is recorded");
            channel.enableLights(true);
            channel.setLightColor(Color.GREEN);
            channel.enableVibration(true);
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) manager.createNotificationChannel(channel);
        }
    }

    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    private void sendSaleNotification(Product product, String customer, int quantity, BigDecimal amountPaid, Bitmap receiptBitmap) {
        Intent intent = new Intent(this, ReceiptActivity.class);
        intent.putExtra("product_name", product.getName());
        intent.putExtra("customer_name", customer);
        intent.putExtra("quantity", quantity);
        intent.putExtra("amount_paid", amountPaid.toPlainString());
        intent.putExtra("category", product.getCategory());

        int requestCode = (int) (System.currentTimeMillis() & 0xfffffff);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                this, requestCode, intent,
                Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_IMMUTABLE : 0
        );

        String content = quantity + " x " + product.getName() + " sold to " + customer + " (KES " + amountPaid.toPlainString() + ")";
        NotificationCompat.BigPictureStyle style = new NotificationCompat.BigPictureStyle()
                .bigPicture(receiptBitmap)
                .setBigContentTitle("Receipt for \"" + customer + "\"")
                .setSummaryText(content);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notifications)
                .setContentTitle("Sale Recorded")
                .setContentText(content)
                .setStyle(style)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent);

        NotificationManagerCompat.from(this).notify(requestCode, builder.build());
    }

    private void incrementOwnerNotificationBadge() {
        SharedPreferences sp = getSharedPreferences("SBMSPreferences", MODE_PRIVATE);
        int current = sp.getInt("owner_unread_" + businessId, 0);
        sp.edit().putInt("owner_unread_" + businessId, current + 1).apply();
    }

    private void openReceipt(Product product, String customer, int quantity, BigDecimal amountPaid) {
        Intent intent = new Intent(this, ReceiptActivity.class);
        intent.putExtra("product_name", product.getName());
        intent.putExtra("customer_name", customer);
        intent.putExtra("quantity", quantity);
        intent.putExtra("amount_paid", amountPaid.toPlainString());
        intent.putExtra("category", product.getCategory());
        startActivity(intent);
    }

    private void persistSale(Product product, String customer, int quantity, BigDecimal amountPaid,
                             String receiptUriString, String paymentMethod, boolean paid, String referenceNumber) {

        Log.d(TAG, "Persisting sale to database and syncing to server");

        SaleRecord record = new SaleRecord();
        record.setBusinessId(businessId);
        record.setProductId(product.getId());
        if (subshopSession && subshopEmployeeId > 0) {
            record.setEmployeeId(subshopEmployeeId);
        }
        record.setCustomerName(customer);
        record.setQuantity(quantity);
        record.setAmountPaidKes(amountPaid.doubleValue());
        record.setCategory(product.getCategory());
        record.setReceiptUriString(receiptUriString);
        record.setTimestampMillis(System.currentTimeMillis());
        record.setPaymentMethod(paymentMethod);
        record.setReferenceNumber(referenceNumber);
        record.paid = paid;

        new SalesRepository(this).addSale(record);

        Call<SaleRecord> call = apiService.recordSale(record);
        call.enqueue(new Callback<SaleRecord>() {
            @Override
            public void onResponse(Call<SaleRecord> call, Response<SaleRecord> response) {
                if (response.isSuccessful()) {
                    Log.d(TAG, "Sale synced to server successfully");
                    Toast.makeText(InventoryActivity.this, "Sale synced to server", Toast.LENGTH_SHORT).show();
                    notifyOwnerAboutSubshopSale(product, quantity, amountPaid);
                } else {
                    Log.e(TAG, "Sale sync failed. Response code: " + response.code());
                    Toast.makeText(InventoryActivity.this, "Sale saved locally (sync failed)", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<SaleRecord> call, Throwable t) {
                Log.e(TAG, "Sale sync network error: " + t.getMessage(), t);
                Toast.makeText(InventoryActivity.this, "Sale saved offline (will sync later)", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void notifyOwnerAboutSubshopSale(Product product, int quantity, BigDecimal amountPaid) {
        if (!subshopSession || subshopEmployeeId <= 0) return;
        SubshopMessage message = new SubshopMessage();
        message.setBusinessId(businessId);
        message.setEmployeeId(subshopEmployeeId);
        String sender = prefsManager.getSubshopEmployeeName();
        message.setSenderName((sender == null || sender.trim().isEmpty()) ? "Subshop User" : sender);
        message.setSenderRole("SUBSHOP");
        message.setMessageType("SALE");
        message.setMessageText("Sale recorded from subshop by "
                + message.getSenderName()
                + ": " + quantity + " x " + product.getName()
                + " (KES " + amountPaid.toPlainString() + ")");
        apiService.sendSubshopMessage(message).enqueue(new Callback<SubshopMessage>() {
            @Override
            public void onResponse(Call<SubshopMessage> call, Response<SubshopMessage> response) {
            }

            @Override
            public void onFailure(Call<SubshopMessage> call, Throwable t) {
            }
        });
    }

    private Bitmap generateReceiptBitmap(Product product, String customer, int quantity, BigDecimal amountPaid) {
        int width = 1080;
        int height = 800;
        Bitmap bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        canvas.drawColor(0xFFFFFFFF);
        Paint title = new Paint(Paint.ANTI_ALIAS_FLAG);
        title.setColor(0xFF000000);
        title.setTextSize(60f);
        Paint body = new Paint(Paint.ANTI_ALIAS_FLAG);
        body.setColor(0xFF333333);
        body.setTextSize(44f);
        int y = 130;
        Bitmap logo = com.example.sbms.utils.BusinessLogoUtil.decodeBitmap(prefsManager.getBusinessLogoBase64());
        if (logo != null) {
            Bitmap scaled = Bitmap.createScaledBitmap(logo, 96, 96, true);
            canvas.drawBitmap(scaled, 40, 28, null);
            scaled.recycle();
            logo.recycle();
            String businessName = prefsManager.getBusinessName();
            if (businessName != null && !businessName.trim().isEmpty()) {
                title.setTextSize(48f);
                canvas.drawText(businessName.trim(), 160, 88, title);
            }
            y = 190;
        } else {
            String businessName = prefsManager.getBusinessName();
            if (businessName != null && !businessName.trim().isEmpty()) {
                title.setTextSize(48f);
                canvas.drawText(businessName.trim(), 40, 72, title);
                y = 145;
            }
        }
        canvas.drawText("Sale Receipt", 40, y, title);
        y += 100;
        canvas.drawText("Customer: " + customer, 40, y, body); y += 70;
        canvas.drawText("Product: " + product.getName(), 40, y, body); y += 70;
        canvas.drawText("Category: " + product.getCategory(), 40, y, body); y += 70;
        canvas.drawText("Quantity: " + quantity, 40, y, body); y += 70;
        canvas.drawText("Amount (KES): " + amountPaid.toPlainString(), 40, y, body); y += 70;
        canvas.drawText("Date: " + android.text.format.DateFormat.format("yyyy-MM-dd HH:mm", System.currentTimeMillis()), 40, y, body);
        return bmp;
    }

    private String saveReceiptBitmap(Bitmap bitmap) {
        try {
            String fileName = "receipt_" + System.currentTimeMillis() + ".png";
            Uri uri;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
                values.put(MediaStore.Downloads.MIME_TYPE, "image/png");
                values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/SBMS");
                uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
            } else {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Images.Media.DISPLAY_NAME, fileName);
                values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/SBMS");
                uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            }
            if (uri != null) {
                try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                    if (out != null) {
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
                        return uri.toString();
                    }
                }
            }
        } catch (Exception ignored) {}
        return null;
    }

    // ========= M-Pesa types & service =========

    interface MpesaService {
        @POST("payments/mpesa/stk-push")
        Call<StkPushInitResponse> initiateStk(@Body StkPushBody body);

        @GET("payments/mpesa/stk-status")
        Call<StkPushStatusResponse> queryStkStatus(@Query("checkoutRequestId") String checkoutRequestId);
    }

    static class StkPushBody {
        public Long businessId;
        public Long productId;
        public Integer quantity;
        public String customerName;
        public String category;
        public Long employeeId;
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
