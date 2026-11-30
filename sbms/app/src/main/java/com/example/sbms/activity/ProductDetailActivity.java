package com.example.sbms.activity;

import android.content.Intent;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import com.bumptech.glide.Glide;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.example.sbms.R;
import com.example.sbms.activity.AddEditProductActivity;

import com.example.sbms.api.ApiClient;
import com.example.sbms.api.ApiService;
import com.example.sbms.model.Product;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ProductDetailActivity extends AppCompatActivity {
    private Toolbar toolbar;
    private ImageView ivProductImage, ivLowStockIndicator;
    private TextView tvProductName, tvProductCategory, tvProductPrice, tvProductStock,
            tvLowStockPoint, tvProductDescription, tvStockStatus;
    private MaterialCardView cardLowStockWarning;
    private FloatingActionButton fabEdit;

    private ApiService apiService;
    private Long productId;
    private Long businessId;
    private Product currentProduct;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_product_detail);

        initViews();
        setupToolbar();
        setupApi();
        getIntentData();
        setupClickListeners();
        loadProductDetails();
    }

    private void initViews() {
        toolbar = findViewById(R.id.toolbar);
        ivProductImage = findViewById(R.id.iv_product_image);
        ivLowStockIndicator = findViewById(R.id.iv_low_stock_indicator);
        tvProductName = findViewById(R.id.tv_product_name);
        tvProductCategory = findViewById(R.id.tv_product_category);
        tvProductPrice = findViewById(R.id.tv_product_price);
        tvProductStock = findViewById(R.id.tv_product_stock);
        tvLowStockPoint = findViewById(R.id.tv_low_stock_point);
        tvProductDescription = findViewById(R.id.tv_product_description);
        tvStockStatus = findViewById(R.id.tv_stock_status);
        cardLowStockWarning = findViewById(R.id.card_low_stock_warning);
        fabEdit = findViewById(R.id.fab_edit);
    }

    private void setupToolbar() {
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("Product Details");
        }
    }

    private void setupApi() {
        apiService = ApiClient.getRetrofitInstance().create(ApiService.class);
    }

    private void getIntentData() {
        productId = getIntent().getLongExtra("product_id", -1);
        businessId = getIntent().getLongExtra("business_id", -1);

        if (productId == -1 || businessId == -1) {
            Toast.makeText(this, "Invalid product data", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    private void setupClickListeners() {
        fabEdit.setOnClickListener(v -> editProduct());

        // Click on image to view full screen (optional feature)
        ivProductImage.setOnClickListener(v -> {
            if (currentProduct != null && currentProduct.getImagePath() != null) {
                showProductImage();
            }
        });
    }

    private void showProductImage() {
        ImageView preview = new ImageView(this);
        preview.setAdjustViewBounds(true);
        preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int padding = (int) (16 * getResources().getDisplayMetrics().density);
        preview.setPadding(padding, padding, padding, padding);
        String path = currentProduct.getImagePath();
        if (path.startsWith("content://") || path.startsWith("file://")) {
            Glide.with(this).load(android.net.Uri.parse(path)).into(preview);
        } else {
            Glide.with(this).load(path).into(preview);
        }
        new AlertDialog.Builder(this)
                .setTitle(currentProduct.getName())
                .setView(preview)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    private void loadProductDetails() {
        Call<Product> call = apiService.getProductById(productId, businessId);
        call.enqueue(new Callback<Product>() {
            @Override
            public void onResponse(Call<Product> call, Response<Product> response) {
                if (response.isSuccessful() && response.body() != null) {
                    currentProduct = response.body();
                    displayProductDetails();
                } else {
                    Toast.makeText(ProductDetailActivity.this, "Product not found", Toast.LENGTH_SHORT).show();
                    finish();
                }
            }

            @Override
            public void onFailure(Call<Product> call, Throwable t) {
                Toast.makeText(ProductDetailActivity.this, "Error loading product: " + t.getMessage(),
                        Toast.LENGTH_SHORT).show();
                finish();
            }
        });
    }

    private void displayProductDetails() {
        if (currentProduct == null) return;

        // Set product name as toolbar title
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(currentProduct.getName());
        }

        // Display product information
        tvProductName.setText(currentProduct.getName());
        tvProductCategory.setText(currentProduct.getCategory());
        tvProductPrice.setText("KSh " + currentProduct.getPrice().toString());
        tvProductStock.setText(String.valueOf(currentProduct.getStock()));
        tvLowStockPoint.setText(String.valueOf(currentProduct.getLowStockPoint()));

        // Set description or hide if empty
        if (currentProduct.getDescription() != null && !currentProduct.getDescription().trim().isEmpty()) {
            tvProductDescription.setText(currentProduct.getDescription());
            tvProductDescription.setVisibility(View.VISIBLE);
        } else {
            tvProductDescription.setVisibility(View.GONE);
        }

        // Handle stock status and low stock warning
        handleStockStatus();

        // Load product image
        loadProductImage();
    }

    private void handleStockStatus() {
        boolean isLowStock = currentProduct.getStock() <= currentProduct.getLowStockPoint();

        if (isLowStock) {
            // Show low stock warning
            cardLowStockWarning.setVisibility(View.VISIBLE);
            ivLowStockIndicator.setVisibility(View.VISIBLE);

            // Set stock status text and color
            if (currentProduct.getStock() == 0) {
                tvStockStatus.setText("Out of Stock");
                tvStockStatus.setTextColor(getResources().getColor(R.color.red));
                tvProductStock.setTextColor(getResources().getColor(R.color.red));
            } else {
                tvStockStatus.setText("Low Stock");
                tvStockStatus.setTextColor(getResources().getColor(R.color.orange));
                tvProductStock.setTextColor(getResources().getColor(R.color.orange));
            }
        } else {
            // Hide low stock warning
            cardLowStockWarning.setVisibility(View.GONE);
            ivLowStockIndicator.setVisibility(View.GONE);

            // Set normal stock status
            tvStockStatus.setText("In Stock");
            tvStockStatus.setTextColor(getResources().getColor(R.color.green));
            tvProductStock.setTextColor(getResources().getColor(R.color.text_primary));
        }
    }

    private void loadProductImage() {
        if (currentProduct.getImagePath() != null && !currentProduct.getImagePath().isEmpty()) {
            Glide.with(this)
                    .load(currentProduct.getImagePath())
                    .placeholder(R.drawable.ic_product_placeholder)
                    .error(R.drawable.ic_product_placeholder)
                    .into(ivProductImage);
        } else {
            ivProductImage.setImageResource(R.drawable.ic_product_placeholder);
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_product_detail, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();

        if (id == android.R.id.home) {
            onBackPressed();
            return true;
        } else if (id == R.id.action_edit) {
            editProduct();
            return true;
        } else if (id == R.id.action_delete) {
            showDeleteConfirmation();
            return true;
        } else if (id == R.id.action_share) {
            shareProduct();
            return true;
        }

        return super.onOptionsItemSelected(item);
    }

    private void editProduct() {
        Intent intent = new Intent(this, AddEditProductActivity.class);
        intent.putExtra("product_id", productId);
        intent.putExtra("business_id", businessId);
        startActivity(intent);
    }

    private void showDeleteConfirmation() {
        new AlertDialog.Builder(this)
                .setTitle("Delete Product")
                .setMessage("Are you sure you want to delete '" + currentProduct.getName() + "'?\n\nThis action cannot be undone.")
                .setPositiveButton("Delete", (dialog, which) -> deleteProduct())
                .setNegativeButton("Cancel", null)
                .setIcon(R.drawable.ic_warning)
                .show();
    }

    private void deleteProduct() {
        Call<Void> call = apiService.deleteProduct(productId, businessId);
        call.enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                if (response.isSuccessful()) {
                    Toast.makeText(ProductDetailActivity.this, "Product deleted successfully", Toast.LENGTH_SHORT).show();
                    setResult(RESULT_OK); // Notify calling activity to refresh
                    finish();
                } else {
                    Toast.makeText(ProductDetailActivity.this, "Failed to delete product", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                Toast.makeText(ProductDetailActivity.this, "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void shareProduct() {
        if (currentProduct == null) return;

        String deepLink = "sbms://order?businessId=" + businessId + "&productId=" + productId;
        String webLink = com.example.sbms.BuildConfig.API_BASE_URL + "order?businessId=" + businessId + "&productId=" + productId;

        String shareText = "Open this product to place an order in SBMS app:\n"
                + webLink + "\n"
                + deepLink + "\n\n" +
                currentProduct.getName() + "\n" +
                "Category: " + currentProduct.getCategory() + "\n" +
                "Price: KSh " + currentProduct.getPrice() + "\n" +
                "Stock: " + currentProduct.getStock() + " units\n";

        if (currentProduct.getDescription() != null && !currentProduct.getDescription().trim().isEmpty()) {
            shareText += currentProduct.getDescription() + "\n";
        }

        shareText += "\nShared from SBMS App";

        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_TEXT, shareText);
        shareIntent.putExtra(Intent.EXTRA_SUBJECT, currentProduct.getName());

        startActivity(Intent.createChooser(shareIntent, "Share Product"));
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Reload product details when returning from edit screen
        if (currentProduct != null) {
            loadProductDetails();
        }
    }
}
