package com.example.sbms.activity;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.TextUtils;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.sbms.R;
import com.example.sbms.api.ApiClient;
import com.example.sbms.api.ApiService;
import com.example.sbms.model.Product;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import java.math.BigDecimal;

public class AddEditProductActivity extends AppCompatActivity {
    private static final int REQUEST_CAMERA = 1001;
    private static final int REQUEST_GALLERY = 1002;
    private static final int REQUEST_PERMISSION = 1003;

    private EditText etName, etStock, etLowStock, etPrice, etDescription;
    private Spinner spinnerCategory;
    private ImageView ivProductImage;
    private Button btnSelectImage, btnSave;

    private ApiService apiService;
    private Long businessId;
    private Long productId; // null for new product
    private String selectedImagePath;
    private boolean isEditMode = false;

    private final String[] categories = {
            "Electronics", "Clothing", "Food & Beverages", "Books",
            "Home & Garden", "Sports", "Beauty", "Automotive", "Other"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_edit_product);

        initViews();
        setupSpinner();
        setupApi();
        getIntentData();
        setupClickListeners();

        if (isEditMode) {
            loadProductData();
        }
    }

    private void initViews() {
        etName = findViewById(R.id.et_product_name);
        etStock = findViewById(R.id.et_stock);
        etLowStock = findViewById(R.id.et_low_stock);
        etPrice = findViewById(R.id.et_price);
        etDescription = findViewById(R.id.et_description);
        spinnerCategory = findViewById(R.id.spinner_category);
        ivProductImage = findViewById(R.id.iv_product_image);
        btnSelectImage = findViewById(R.id.btn_select_image);
        btnSave = findViewById(R.id.btn_save_product);
    }

    private void setupSpinner() {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, categories);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerCategory.setAdapter(adapter);
    }

    private void setupApi() {
        apiService = ApiClient.getRetrofitInstance().create(ApiService.class);
    }

    private void getIntentData() {
        businessId = getIntent().getLongExtra("business_id", -1);
        productId = getIntent().getLongExtra("product_id", -1);

        if (productId != -1) {
            isEditMode = true;
            setTitle("Edit Product");
            btnSave.setText("Update Product");
        } else {
            setTitle("Add Product");
            btnSave.setText("Save Product");
        }
    }

    private void setupClickListeners() {
        btnSelectImage.setOnClickListener(v -> showImagePickerDialog());
        btnSave.setOnClickListener(v -> saveProduct());
    }

    private void showImagePickerDialog() {
        String[] options = {"Camera", "Gallery"};
        new AlertDialog.Builder(this)
                .setTitle("Select Image")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        checkCameraPermission();
                    } else {
                        openGallery();
                    }
                })
                .show();
    }

    private void checkCameraPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.CAMERA}, REQUEST_PERMISSION);
        } else {
            openCamera();
        }
    }

    private void openCamera() {
        Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        if (intent.resolveActivity(getPackageManager()) != null) {
            startActivityForResult(intent, REQUEST_CAMERA);
        }
    }

    private void openGallery() {
        Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        startActivityForResult(intent, REQUEST_GALLERY);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (resultCode == RESULT_OK) {
            if (requestCode == REQUEST_CAMERA && data != null) {
                Bundle extras = data.getExtras();
                Bitmap imageBitmap = (Bitmap) extras.get("data");
                ivProductImage.setImageBitmap(imageBitmap);
                // In a real app, you'd save this bitmap and get the path
                selectedImagePath = "camera_image_path"; // Placeholder
            } else if (requestCode == REQUEST_GALLERY && data != null) {
                Uri imageUri = data.getData();
                ivProductImage.setImageURI(imageUri);
                selectedImagePath = imageUri.toString();
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_PERMISSION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                openCamera();
            } else {
                Toast.makeText(this, "Camera permission required", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void loadProductData() {
        // This would typically load from API, but for simplicity,
        // we'll assume the product data is passed via Intent or loaded here
        // You would make an API call to get product details by ID
    }

    private void saveProduct() {
        if (!validateInput()) {
            return;
        }

        Product product = new Product();
        product.setName(etName.getText().toString().trim());
        product.setStock(Integer.parseInt(etStock.getText().toString().trim()));
        product.setLowStockPoint(Integer.parseInt(etLowStock.getText().toString().trim()));
        product.setPrice(new BigDecimal(etPrice.getText().toString().trim()));
        product.setCategory(spinnerCategory.getSelectedItem().toString());
        product.setDescription(etDescription.getText().toString().trim());
        product.setImagePath(selectedImagePath);

        Call<Product> call;
        if (isEditMode) {
            call = apiService.updateProduct(productId, businessId, product);
        } else {
            call = apiService.createProduct(businessId, product);
        }

        call.enqueue(new Callback<Product>() {
            @Override
            public void onResponse(Call<Product> call, Response<Product> response) {
                if (response.isSuccessful()) {
                    Toast.makeText(AddEditProductActivity.this,
                            isEditMode ? "Product updated" : "Product created",
                            Toast.LENGTH_SHORT).show();
                    finish();
                } else {
                    Toast.makeText(AddEditProductActivity.this,
                            "Failed to save product", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<Product> call, Throwable t) {
                Toast.makeText(AddEditProductActivity.this,
                        "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private boolean validateInput() {
        if (TextUtils.isEmpty(etName.getText())) {
            etName.setError("Product name is required");
            return false;
        }

        if (TextUtils.isEmpty(etStock.getText())) {
            etStock.setError("Stock is required");
            return false;
        }

        if (TextUtils.isEmpty(etLowStock.getText())) {
            etLowStock.setError("Low stock point is required");
            return false;
        }

        if (TextUtils.isEmpty(etPrice.getText())) {
            etPrice.setError("Price is required");
            return false;
        }

        try {
            int stock = Integer.parseInt(etStock.getText().toString());
            int lowStock = Integer.parseInt(etLowStock.getText().toString());
            BigDecimal price = new BigDecimal(etPrice.getText().toString());

            if (stock < 0) {
                etStock.setError("Stock cannot be negative");
                return false;
            }

            if (lowStock < 0) {
                etLowStock.setError("Low stock point cannot be negative");
                return false;
            }

            if (price.compareTo(BigDecimal.ZERO) <= 0) {
                etPrice.setError("Price must be greater than 0");
                return false;
            }

        } catch (NumberFormatException e) {
            Toast.makeText(this, "Please enter valid numbers", Toast.LENGTH_SHORT).show();
            return false;
        }

        return true;
    }
}
