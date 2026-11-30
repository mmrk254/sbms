package com.example.sbms.activity;

import android.content.ContentValues;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.example.sbms.R;

import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class ReceiptActivity extends AppCompatActivity {

    private TextView tvTitle, tvProduct, tvCustomer, tvQuantity, tvAmount, tvCategory, tvTimestamp;
    private Button btnSave;
    private ImageView ivBusinessLogo;
    private View receiptCard;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_receipt);

        initViews();
        populateFromIntent();
        btnSave.setOnClickListener(v -> saveAsImage());
    }

    private void initViews() {
        tvTitle = findViewById(R.id.tv_title);
        tvProduct = findViewById(R.id.tv_product);
        tvCustomer = findViewById(R.id.tv_customer);
        tvQuantity = findViewById(R.id.tv_quantity);
        tvAmount = findViewById(R.id.tv_amount);
        tvCategory = findViewById(R.id.tv_category);
        tvTimestamp = findViewById(R.id.tv_timestamp);
        btnSave = findViewById(R.id.btn_save_pdf);
        receiptCard = findViewById(R.id.card_receipt);
        ivBusinessLogo = findViewById(R.id.iv_business_logo);
        com.example.sbms.utils.PreferencesManager preferences =
                new com.example.sbms.utils.PreferencesManager(this);
        Bitmap logo = com.example.sbms.utils.BusinessLogoUtil.decodeBitmap(preferences.getBusinessLogoBase64());
        if (logo != null) {
            ivBusinessLogo.setImageBitmap(logo);
            ivBusinessLogo.setVisibility(View.VISIBLE);
        } else if (preferences.getBusinessId() > 0) {
            com.example.sbms.api.ApiService api = com.example.sbms.api.ApiClient.getRetrofitInstance()
                    .create(com.example.sbms.api.ApiService.class);
            api.getBusinessLogo(preferences.getBusinessId()).enqueue(
                    new retrofit2.Callback<java.util.Map<String, String>>() {
                        @Override public void onResponse(retrofit2.Call<java.util.Map<String, String>> call,
                                                         retrofit2.Response<java.util.Map<String, String>> response) {
                            if (!response.isSuccessful() || response.body() == null) return;
                            String encoded = response.body().get("logoBase64");
                            if (encoded == null || encoded.isBlank()) return;
                            preferences.setBusinessLogoBase64(encoded);
                            Bitmap remoteLogo = com.example.sbms.utils.BusinessLogoUtil.decodeBitmap(encoded);
                            if (remoteLogo != null) {
                                ivBusinessLogo.setImageBitmap(remoteLogo);
                                ivBusinessLogo.setVisibility(View.VISIBLE);
                            }
                        }
                        @Override public void onFailure(retrofit2.Call<java.util.Map<String, String>> call, Throwable error) { }
                    });
        }
    }

    private void populateFromIntent() {
        String businessName = new com.example.sbms.utils.PreferencesManager(this).getBusinessName();
        String productName = getIntent().getStringExtra("product_name");
        String customerName = getIntent().getStringExtra("customer_name");
        int quantity = getIntent().getIntExtra("quantity", 0);
        String amountPaid = getIntent().getStringExtra("amount_paid");
        String category = getIntent().getStringExtra("category");
        String timestamp = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(new Date());

        tvTitle.setText(businessName == null || businessName.trim().isEmpty()
                ? "Sale Receipt" : businessName.trim() + "\nSale Receipt");
        tvProduct.setText("Product: " + productName);
        tvCustomer.setText("Customer: " + customerName);
        tvQuantity.setText("Quantity: " + quantity);
        tvAmount.setText("Amount Paid (KES): " + amountPaid);
        tvCategory.setText("Category: " + category);
        tvTimestamp.setText(timestamp);
    }

    private void saveAsImage() {
        Bitmap bitmap = createBitmapFromView(receiptCard);
        if (bitmap == null) {
            Toast.makeText(this, "Failed to generate receipt image", Toast.LENGTH_SHORT).show();
            return;
        }

        String fileName = "receipt_" + System.currentTimeMillis() + ".png";
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
                values.put(MediaStore.Downloads.MIME_TYPE, "image/png");
                values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/SBMS");
                Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                if (uri == null) throw new IllegalStateException("Cannot create download entry");
                OutputStream out = getContentResolver().openOutputStream(uri);
                if (out == null) throw new IllegalStateException("Cannot open output stream");
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
                out.flush();
                out.close();
                Toast.makeText(this, "Receipt saved to Downloads/SBMS", Toast.LENGTH_LONG).show();
            } else {
                // For legacy devices, write to Pictures/SBMS to avoid primary downloads restriction
                ContentValues values = new ContentValues();
                values.put(MediaStore.Images.Media.DISPLAY_NAME, fileName);
                values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/SBMS");
                Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
                if (uri == null) throw new IllegalStateException("Cannot create image entry");
                OutputStream out = getContentResolver().openOutputStream(uri);
                if (out == null) throw new IllegalStateException("Cannot open output stream");
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
                out.flush();
                out.close();
                Toast.makeText(this, "Receipt saved to Pictures/SBMS", Toast.LENGTH_LONG).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, "Save failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private Bitmap createBitmapFromView(View view) {
        try {
            Bitmap bitmap = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            canvas.drawColor(Color.WHITE);
            view.draw(canvas);
            return bitmap;
        } catch (Exception e) {
            return null;
        }
    }
}


