package com.example.sbms.activity;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.text.TextUtils;
import android.util.Base64;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import com.example.sbms.R;
import com.example.sbms.api.ApiClient;
import com.example.sbms.api.ApiService;
import com.example.sbms.model.Product;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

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
    private Uri currentPhotoUri;
    private boolean isEditMode = false;
    private boolean hasImage = false;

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
        String[] options = {"Camera", "Gallery", "Remove Image"};
        new AlertDialog.Builder(this)
                .setTitle("Select Image")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        checkCameraPermission();
                    } else if (which == 1) {
                        openGallery();
                    } else {
                        removeImage();
                    }
                })
                .show();
    }

    private void checkCameraPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.CAMERA}, REQUEST_PERMISSION);
            } else {
                openCamera();
            }
        } else {
            openCamera();
        }
    }

    private void openCamera() {
        Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        if (intent.resolveActivity(getPackageManager()) != null) {
            // Create a file to save the image
            File photoFile = createImageFile();
            if (photoFile != null) {
                currentPhotoUri = FileProvider.getUriForFile(this,
                        getPackageName() + ".fileprovider",
                        photoFile);
                intent.putExtra(MediaStore.EXTRA_OUTPUT, currentPhotoUri);
                startActivityForResult(intent, REQUEST_CAMERA);
            } else {
                Toast.makeText(this, "Error creating image file", Toast.LENGTH_SHORT).show();
            }
        } else {
            Toast.makeText(this, "No camera app available", Toast.LENGTH_SHORT).show();
        }
    }

    private void openGallery() {
        Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        intent.setType("image/*");
        startActivityForResult(intent, REQUEST_GALLERY);
    }

    private File createImageFile() {
        try {
            String timeStamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date());
            String imageFileName = "PRODUCT_" + timeStamp;
            File storageDir = getExternalFilesDir(Environment.DIRECTORY_PICTURES);

            if (storageDir != null && !storageDir.exists()) {
                storageDir.mkdirs();
            }

            File image = File.createTempFile(imageFileName, ".jpg", storageDir);
            selectedImagePath = image.getAbsolutePath();
            return image;
        } catch (IOException e) {
            e.printStackTrace();
            return null;
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (resultCode == RESULT_OK) {
            try {
                if (requestCode == REQUEST_CAMERA) {
                    // Image was saved to currentPhotoUri
                    if (currentPhotoUri != null) {
                        ivProductImage.setImageURI(currentPhotoUri);
                        hasImage = true;
                        Toast.makeText(this, "Image captured", Toast.LENGTH_SHORT).show();
                    }
                } else if (requestCode == REQUEST_GALLERY && data != null) {
                    Uri imageUri = data.getData();
                    if (imageUri != null) {
                        // Save gallery image to app storage
                        File savedFile = saveGalleryImageToFile(imageUri);
                        if (savedFile != null) {
                            selectedImagePath = savedFile.getAbsolutePath();
                            ivProductImage.setImageURI(Uri.fromFile(savedFile));
                            hasImage = true;
                            Toast.makeText(this, "Image selected", Toast.LENGTH_SHORT).show();
                        }
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
                Toast.makeText(this, "Error processing image: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        }
    }

    private File saveGalleryImageToFile(Uri imageUri) {
        try {
            InputStream inputStream = getContentResolver().openInputStream(imageUri);
            if (inputStream == null) return null;

            String timeStamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date());
            String imageFileName = "PRODUCT_" + timeStamp + ".jpg";
            File storageDir = getExternalFilesDir(Environment.DIRECTORY_PICTURES);

            if (storageDir != null && !storageDir.exists()) {
                storageDir.mkdirs();
            }

            File outputFile = new File(storageDir, imageFileName);
            FileOutputStream outputStream = new FileOutputStream(outputFile);

            byte[] buffer = new byte[4096];
            int bytesRead;
            while ((bytesRead = inputStream.read(buffer)) != -1) {
                outputStream.write(buffer, 0, bytesRead);
            }

            outputStream.close();
            inputStream.close();

            selectedImagePath = outputFile.getAbsolutePath();
            return outputFile;

        } catch (IOException e) {
            e.printStackTrace();
            return null;
        }
    }

    private void removeImage() {
        ivProductImage.setImageResource(R.drawable.ic_product_placeholder);
        selectedImagePath = null;
        currentPhotoUri = null;
        hasImage = false;
        Toast.makeText(this, "Image removed", Toast.LENGTH_SHORT).show();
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
        if (productId == null || productId == -1) return;

        // Load product details from API
        apiService.getProductById(productId, businessId).enqueue(new Callback<Product>() {
            @Override
            public void onResponse(Call<Product> call, Response<Product> response) {
                if (response.isSuccessful() && response.body() != null) {
                    Product product = response.body();
                    populateFields(product);
                } else {
                    Toast.makeText(AddEditProductActivity.this,
                            "Failed to load product", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<Product> call, Throwable t) {
                Toast.makeText(AddEditProductActivity.this,
                        "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void populateFields(Product product) {
        etName.setText(product.getName());
        etStock.setText(String.valueOf(product.getStock()));
        etLowStock.setText(String.valueOf(product.getLowStockPoint()));
        etPrice.setText(product.getPrice().toString());
        etDescription.setText(product.getDescription());

        // Set category spinner
        String category = product.getCategory();
        if (category != null) {
            for (int i = 0; i < categories.length; i++) {
                if (categories[i].equals(category)) {
                    spinnerCategory.setSelection(i);
                    break;
                }
            }
        }

        // Load image if available
        String imagePath = product.getImagePath();
        if (imagePath != null && !imagePath.isEmpty()) {
            selectedImagePath = imagePath;
            hasImage = true;

            // Try to load from file path
            File imageFile = new File(imagePath);
            if (imageFile.exists()) {
                ivProductImage.setImageURI(Uri.fromFile(imageFile));
            } else {
                // If file doesn't exist, show placeholder
                ivProductImage.setImageResource(R.drawable.ic_product_placeholder);
            }
        }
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

        // Set image path (can be null if no image)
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
                            isEditMode ? "Product updated successfully" : "Product created successfully",
                            Toast.LENGTH_SHORT).show();
                    setResult(RESULT_OK);
                    finish();
                } else {
                    Toast.makeText(AddEditProductActivity.this,
                            "Failed to save product: " + response.message(), Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<Product> call, Throwable t) {
                Toast.makeText(AddEditProductActivity.this,
                        "Network error: " + t.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }

    private boolean validateInput() {
        if (TextUtils.isEmpty(etName.getText())) {
            etName.setError("Product name is required");
            etName.requestFocus();
            return false;
        }

        if (TextUtils.isEmpty(etStock.getText())) {
            etStock.setError("Stock is required");
            etStock.requestFocus();
            return false;
        }

        if (TextUtils.isEmpty(etLowStock.getText())) {
            etLowStock.setError("Low stock point is required");
            etLowStock.requestFocus();
            return false;
        }

        if (TextUtils.isEmpty(etPrice.getText())) {
            etPrice.setError("Price is required");
            etPrice.requestFocus();
            return false;
        }

        try {
            int stock = Integer.parseInt(etStock.getText().toString().trim());
            int lowStock = Integer.parseInt(etLowStock.getText().toString().trim());
            BigDecimal price = new BigDecimal(etPrice.getText().toString().trim());

            if (stock < 0) {
                etStock.setError("Stock cannot be negative");
                etStock.requestFocus();
                return false;
            }

            if (lowStock < 0) {
                etLowStock.setError("Low stock point cannot be negative");
                etLowStock.requestFocus();
                return false;
            }

            if (price.compareTo(BigDecimal.ZERO) <= 0) {
                etPrice.setError("Price must be greater than 0");
                etPrice.requestFocus();
                return false;
            }

        } catch (NumberFormatException e) {
            Toast.makeText(this, "Please enter valid numbers", Toast.LENGTH_SHORT).show();
            return false;
        }

        return true;
    }
}