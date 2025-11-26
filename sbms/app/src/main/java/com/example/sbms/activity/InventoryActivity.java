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

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.net.Uri;
import android.content.ContentValues;
import android.os.Environment;
import android.provider.MediaStore;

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

    private static final String NOTIFICATION_CHANNEL_ID = "sales_channel";

    private Toolbar toolbar;
    private RecyclerView recyclerView;
    private View progressBar;

    private ApiService apiService;
    private MpesaService mpesaService;
    private Long businessId;

    private final List<Product> allProducts = new ArrayList<>();
    private InventoryAdapter adapter;

    // Polling config for STK status
    private static final long STK_POLL_INTERVAL_MS = 2500; // 2.5s
    private static final long STK_POLL_TIMEOUT_MS = 60_000; // 60s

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

        initViews();
        setupToolbar();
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
    }

    private void resolveBusinessId() {
        businessId = getIntent().getLongExtra("business_id", -1);
        if (businessId == -1) {
            SharedPreferences prefs = getSharedPreferences("user_prefs", MODE_PRIVATE);
            businessId = prefs.getLong("business_id", -1);
        }
    }

    private void setupRecycler() {
        adapter = new InventoryAdapter(new ArrayList<>(), this);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(adapter);
    }

    private void loadProducts() {
        progressBar.setVisibility(View.VISIBLE);
        Call<List<Product>> call = apiService.getAllProducts(businessId);
        call.enqueue(new Callback<List<Product>>() {
            @Override
            public void onResponse(Call<List<Product>> call, Response<List<Product>> response) {
                progressBar.setVisibility(View.GONE);
                if (response.isSuccessful() && response.body() != null) {
                    allProducts.clear();
                    allProducts.addAll(response.body());
                    adapter.updateSections(groupByCategory(allProducts));
                } else {
                    Toast.makeText(InventoryActivity.this, "Failed to load inventory", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<List<Product>> call, Throwable t) {
                progressBar.setVisibility(View.GONE);
                Toast.makeText(InventoryActivity.this, "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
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
        showRecordSaleDialog(product);
    }

    @Override
    public void performSale(Product product, String customer, int qty, BigDecimal amount, String paymentMethod, boolean paid) {
        // Generate receipt bitmap
        Bitmap receiptBitmap = generateReceiptBitmap(product, customer, qty, amount);

        // Save receipt to storage
        String receiptUri = saveReceiptBitmap(receiptBitmap);

        // Persist sale to database and sync with server
        persistSale(product, customer, qty, amount, receiptUri, paymentMethod, paid);

        // Show notification if permission granted
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            sendSaleNotification(product, customer, qty, amount, receiptBitmap);
        }

        // Open receipt activity
        openReceipt(product, customer, qty, amount);

        // Reload products to update stock
        loadProducts();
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

        dialog.setOnShowListener(dlg -> {
            Button btn = dialog.getButton(AlertDialog.BUTTON_POSITIVE);

            rgPayment.setOnCheckedChangeListener((g, id) -> {
                boolean isMpesa = id == R.id.rb_mpesa;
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

                if ("Mpesa".equals(paymentMethod)) {
                    String phone = etMpesaPhone != null ? etMpesaPhone.getText().toString().trim() : "";
                    if (!isValidMsisdn(phone)) {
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
                            InventoryActivity.this.performSale(product, customer, qty, ref.cashPaid, paymentMethod, true);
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

        // 1) Initiate STK Push
        StkPushBody body = new StkPushBody();
        body.amount = amount.intValue(); // STK expects integer KES
        body.phone = phone;
        body.accountRef = product.getName();
        body.description = "Purchase of " + qty + " x " + product.getName();
        body.businessId = businessId;

        AlertDialog waiting = new AlertDialog.Builder(this)
                .setCancelable(false)
                .setMessage("Sending M-Pesa STK prompt to " + phone + "…")
                .setNegativeButton("Cancel", (d, w) -> {
                    // User can dismiss; polling stops via onDismiss listener
                })
                .create();
        waiting.show();

        mpesaService.initiateStk(body).enqueue(new Callback<StkPushInitResponse>() {
            @Override
            public void onResponse(Call<StkPushInitResponse> call, Response<StkPushInitResponse> response) {
                if (!response.isSuccessful() || response.body() == null) {
                    waiting.dismiss();
                    saveBtn.setEnabled(true);
                    saveBtn.setText("Save");
                    String errorMsg = "Failed to start M-Pesa: " + response.code();
                    if (response.code() == 404) {
                        errorMsg = "M-Pesa endpoint not found. Please check your backend configuration.";
                    }
                    Toast.makeText(InventoryActivity.this, errorMsg, Toast.LENGTH_LONG).show();
                    return;
                }

                StkPushInitResponse init = response.body();
                String checkoutId = init.checkoutRequestId;
                if (TextUtils.isEmpty(checkoutId)) {
                    waiting.dismiss();
                    saveBtn.setEnabled(true);
                    saveBtn.setText("Save");
                    Toast.makeText(InventoryActivity.this, "No CheckoutRequestID received", Toast.LENGTH_SHORT).show();
                    return;
                }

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
                    }

                    @Override
                    public void onPending(String msg) {
                        waiting.setMessage("Waiting for customer to confirm on phone…");
                    }

                    @Override
                    public void onSuccess(StkPushStatusResponse status) {
                        waiting.dismiss();
                        parentDialog.dismiss();
                        saveBtn.setEnabled(true);
                        saveBtn.setText("Save");

                        // Successful payment → record sale as paid
                        InventoryActivity.this.performSale(product, customer, qty, amount, "Mpesa", true);
                        Toast.makeText(InventoryActivity.this, "M-Pesa success: " + status.resultDesc, Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onFailure(StkPushStatusResponse status) {
                        waiting.dismiss();
                        saveBtn.setEnabled(true);
                        saveBtn.setText("Save");
                        String reason = status != null ? status.resultDesc : "Payment failed";
                        Toast.makeText(InventoryActivity.this, "M-Pesa failed: " + reason, Toast.LENGTH_LONG).show();
                    }
                }, waiting);
            }

            @Override
            public void onFailure(Call<StkPushInitResponse> call, Throwable t) {
                waiting.dismiss();
                saveBtn.setEnabled(true);
                saveBtn.setText("Save");
                Toast.makeText(InventoryActivity.this, "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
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
            mpesaService.queryStkStatus(checkoutRequestId).enqueue(new Callback<StkPushStatusResponse>() {
                @Override
                public void onResponse(Call<StkPushStatusResponse> call, Response<StkPushStatusResponse> response) {
                    if (!response.isSuccessful() || response.body() == null) {
                        listener.onPending("Pending…");
                        h.postDelayed(task[0], STK_POLL_INTERVAL_MS);
                        return;
                    }
                    StkPushStatusResponse s = response.body();
                    if ("Success".equalsIgnoreCase(s.status) || s.resultCode != null && s.resultCode == 0) {
                        listener.onSuccess(s);
                    } else if ("Failed".equalsIgnoreCase(s.status) || (s.resultCode != null && s.resultCode != 0)) {
                        listener.onFailure(s);
                    } else {
                        listener.onPending("Pending…");
                        h.postDelayed(task[0], STK_POLL_INTERVAL_MS);
                    }
                }

                @Override
                public void onFailure(Call<StkPushStatusResponse> call, Throwable t) {
                    listener.onPending("Pending…");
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

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    NOTIFICATION_CHANNEL_ID,
                    "Sales Notifications",
                    NotificationManager.IMPORTANCE_DEFAULT
            );
            channel.setDescription("Notifies when a sale is recorded");
            channel.enableLights(true);
            channel.setLightColor(Color.GREEN);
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
                .setAutoCancel(true)
                .setContentIntent(pendingIntent);

        NotificationManagerCompat.from(this).notify(requestCode, builder.build());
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
                             String receiptUriString, String paymentMethod, boolean paid) {

        SaleRecord record = new SaleRecord();
        record.setBusinessId(businessId);
        record.setProductId(product.getId());
        record.setCustomerName(customer);
        record.setQuantity(quantity);
        record.setAmountPaidKes(amountPaid.doubleValue());
        record.setCategory(product.getCategory());
        record.setReceiptUriString(receiptUriString);
        record.setTimestampMillis(System.currentTimeMillis());
        record.paymentMethod = paymentMethod;
        record.paid = paid;

        new SalesRepository(this).addSale(record);

        Call<SaleRecord> call = apiService.recordSale(record);
        call.enqueue(new Callback<SaleRecord>() {
            @Override
            public void onResponse(Call<SaleRecord> call, Response<SaleRecord> response) {
                if (response.isSuccessful()) {
                    Toast.makeText(InventoryActivity.this, "✓ Sale synced to server", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(InventoryActivity.this, "⚠ Sale saved locally (sync failed)", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<SaleRecord> call, Throwable t) {
                Toast.makeText(InventoryActivity.this, "⚠ Sale saved offline (will sync later)", Toast.LENGTH_SHORT).show();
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
        int y = 120;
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