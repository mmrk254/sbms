package com.example.sbms.activity;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.appcompat.widget.SearchView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.example.sbms.R;
import com.example.sbms.adapter.ProductAdapter;
import com.example.sbms.api.ApiClient;
import com.example.sbms.api.ApiService;
import com.example.sbms.model.Product;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import java.util.ArrayList;
import java.util.List;

public class ProductListActivity extends AppCompatActivity implements ProductAdapter.OnProductClickListener {
    private RecyclerView recyclerView;
    private ProductAdapter adapter;
    private SwipeRefreshLayout swipeRefresh;
    private FloatingActionButton fabAdd;
    private Spinner categorySpinner;
    private SearchView searchView;

    private ApiService apiService;
    private List<Product> allProducts = new ArrayList<>();
    private List<Product> filteredProducts = new ArrayList<>();
    private List<String> categories = new ArrayList<>();
    private Long businessId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_product_list);

        setupToolbar();
        initViews();
        setupRecyclerView();
        setupApi();
        getBusinessId();
        loadProducts();
        loadCategories();
    }

    private void setupToolbar() {
        Toolbar toolbar = findViewById(R.id.toolbar);
        if (toolbar != null) {
            setSupportActionBar(toolbar);
            if (getSupportActionBar() != null) {
                getSupportActionBar().setDisplayHomeAsUpEnabled(true);
                getSupportActionBar().setTitle(getString(R.string.products));
            }
            toolbar.setNavigationOnClickListener(v -> finish());
        }
    }

    private void initViews() {
        recyclerView = findViewById(R.id.rv_products);
        swipeRefresh = findViewById(R.id.swipe_refresh);
        fabAdd = findViewById(R.id.fab_add_product);
        categorySpinner = findViewById(R.id.spinner_category);

        fabAdd.setOnClickListener(v -> {
            Intent intent = new Intent(this, AddEditProductActivity.class);
            intent.putExtra("business_id", businessId);
            startActivity(intent);
        });

        swipeRefresh.setOnRefreshListener(this::loadProducts);
    }

    private void setupRecyclerView() {
        adapter = new ProductAdapter(this, filteredProducts);
        adapter.setOnProductClickListener(this);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(adapter);
    }

    private void setupApi() {
        apiService = ApiClient.getRetrofitInstance().create(ApiService.class);
    }

    private void getBusinessId() {
        // Prefer value passed via Intent, then fall back to SharedPreferences
        Intent intent = getIntent();
        long fromIntent = intent != null ? intent.getLongExtra("business_id", -1) : -1;
        if (fromIntent != -1) {
            businessId = fromIntent;
        } else {
            SharedPreferences prefs = getSharedPreferences("user_prefs", MODE_PRIVATE);
            businessId = prefs.getLong("business_id", -1);
        }

        if (businessId == -1) {
            Toast.makeText(this, "Business ID not found", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    private void loadProducts() {
        swipeRefresh.setRefreshing(true);

        Call<List<Product>> call = apiService.getAllProducts(businessId);
        call.enqueue(new Callback<List<Product>>() {
            @Override
            public void onResponse(Call<List<Product>> call, Response<List<Product>> response) {
                swipeRefresh.setRefreshing(false);

                if (response.isSuccessful() && response.body() != null) {
                    allProducts = response.body();
                    filteredProducts.clear();
                    filteredProducts.addAll(allProducts);
                    adapter.updateProducts(filteredProducts);
                } else {
                    Toast.makeText(ProductListActivity.this, "Failed to load products", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<List<Product>> call, Throwable t) {
                swipeRefresh.setRefreshing(false);
                Toast.makeText(ProductListActivity.this, "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void loadCategories() {
        Call<List<String>> call = apiService.getCategories(businessId);
        call.enqueue(new Callback<List<String>>() {
            @Override
            public void onResponse(Call<List<String>> call, Response<List<String>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    categories.clear();
                    categories.add("All Categories");
                    categories.add("Low Stock");
                    categories.addAll(response.body());

                    ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(
                            ProductListActivity.this,
                            android.R.layout.simple_spinner_item,
                            categories
                    );
                    spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                    categorySpinner.setAdapter(spinnerAdapter);

                    categorySpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                        @Override
                        public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                            filterProducts(categories.get(position));
                        }

                        @Override
                        public void onNothingSelected(AdapterView<?> parent) {}
                    });
                }
            }

            @Override
            public void onFailure(Call<List<String>> call, Throwable t) {
                Toast.makeText(ProductListActivity.this, "Failed to load categories", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void filterProducts(String category) {
        if ("All Categories".equals(category)) {
            filteredProducts.clear();
            filteredProducts.addAll(allProducts);
            adapter.updateProducts(filteredProducts);
        } else if ("Low Stock".equals(category)) {
            loadLowStockProducts();
        } else {
            // Filter by specific category
            Call<List<Product>> call = apiService.getProductsByCategory(businessId, category);
            call.enqueue(new Callback<List<Product>>() {
                @Override
                public void onResponse(Call<List<Product>> call, Response<List<Product>> response) {
                    if (response.isSuccessful() && response.body() != null) {
                        filteredProducts.clear();
                        filteredProducts.addAll(response.body());
                        adapter.updateProducts(filteredProducts);
                    }
                }

                @Override
                public void onFailure(Call<List<Product>> call, Throwable t) {
                    Toast.makeText(ProductListActivity.this, "Failed to filter products", Toast.LENGTH_SHORT).show();
                }
            });
        }
    }

    private void loadLowStockProducts() {
        Call<List<Product>> call = apiService.getLowStockProducts(businessId);
        call.enqueue(new Callback<List<Product>>() {
            @Override
            public void onResponse(Call<List<Product>> call, Response<List<Product>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    filteredProducts.clear();
                    filteredProducts.addAll(response.body());
                    adapter.updateProducts(filteredProducts);
                }
            }

            @Override
            public void onFailure(Call<List<Product>> call, Throwable t) {
                Toast.makeText(ProductListActivity.this, "Failed to load low stock products", Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_product_list, menu);

        MenuItem searchItem = menu.findItem(R.id.action_search);
        searchView = (SearchView) searchItem.getActionView();
        searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String query) {
                return false;
            }

            @Override
            public boolean onQueryTextChange(String newText) {
                filterProductsByName(newText);
                return true;
            }
        });

        return true;
    }

    private void filterProductsByName(String query) {
        List<Product> filtered = new ArrayList<>();
        for (Product product : allProducts) {
            if (product.getName().toLowerCase().contains(query.toLowerCase())) {
                filtered.add(product);
            }
        }
        filteredProducts.clear();
        filteredProducts.addAll(filtered);
        adapter.updateProducts(filteredProducts);
    }

    @Override
    public void onProductClick(Product product) {
        Intent intent = new Intent(this, ProductDetailActivity.class);
        intent.putExtra("product_id", product.getId());
        intent.putExtra("business_id", businessId);
        startActivity(intent);
    }

    @Override
    public void onProductLongClick(Product product) {
        new AlertDialog.Builder(this)
                .setTitle("Product Options")
                .setItems(new String[]{"Edit", "Delete"}, (dialog, which) -> {
                    if (which == 0) {
                        // Edit
                        Intent intent = new Intent(this, AddEditProductActivity.class);
                        intent.putExtra("product_id", product.getId());
                        intent.putExtra("business_id", businessId);
                        startActivity(intent);
                    } else {
                        // Delete
                        deleteProduct(product);
                    }
                })
                .show();
    }

    private void deleteProduct(Product product) {
        new AlertDialog.Builder(this)
                .setTitle("Delete Product")
                .setMessage("Are you sure you want to delete " + product.getName() + "?")
                .setPositiveButton("Delete", (dialog, which) -> {
                    Call<Void> call = apiService.deleteProduct(product.getId(), businessId);
                    call.enqueue(new Callback<Void>() {
                        @Override
                        public void onResponse(Call<Void> call, Response<Void> response) {
                            if (response.isSuccessful()) {
                                Toast.makeText(ProductListActivity.this, "Product deleted", Toast.LENGTH_SHORT).show();
                                loadProducts();
                            } else {
                                Toast.makeText(ProductListActivity.this, "Failed to delete product", Toast.LENGTH_SHORT).show();
                            }
                        }

                        @Override
                        public void onFailure(Call<Void> call, Throwable t) {
                            Toast.makeText(ProductListActivity.this, "Network error", Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadProducts();
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}
