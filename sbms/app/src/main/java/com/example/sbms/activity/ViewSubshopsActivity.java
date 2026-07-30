package com.example.sbms.activity;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.example.sbms.R;
import com.example.sbms.api.ApiClient;
import com.example.sbms.api.ApiService;
import com.example.sbms.model.SubshopAccountItem;
import com.example.sbms.utils.PreferencesManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ViewSubshopsActivity extends AppCompatActivity {

    private ApiService apiService;
    private long businessId;
    private SwipeRefreshLayout swipeRefresh;
    private SubshopAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_view_subshops);

        businessId = getIntent().getLongExtra("business_id", -1L);
        if (businessId == -1L) businessId = new PreferencesManager(this).getBusinessId();

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("View Subshops");
        }

        apiService = ApiClient.getRetrofitInstance().create(ApiService.class);
        RecyclerView rv = findViewById(R.id.rvSubshops);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new SubshopAdapter(new ArrayList<>(), item -> confirmDelete(item));
        rv.setAdapter(adapter);

        EditText etSearch = findViewById(R.id.etSearchSubshops);
        if (etSearch != null) {
            etSearch.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                    adapter.filter(s == null ? "" : s.toString());
                }
                @Override public void afterTextChanged(Editable s) {}
            });
        }

        swipeRefresh = findViewById(R.id.swipeRefresh);
        swipeRefresh.setOnRefreshListener(this::loadSubshops);

        loadSubshops();
    }

    private void loadSubshops() {
        if (businessId == -1L) {
            Toast.makeText(this, "Business ID not found", Toast.LENGTH_SHORT).show();
            if (swipeRefresh != null) swipeRefresh.setRefreshing(false);
            return;
        }
        if (swipeRefresh != null) swipeRefresh.setRefreshing(true);
        apiService.getSubshopAccounts(businessId).enqueue(new Callback<List<SubshopAccountItem>>() {
            @Override
            public void onResponse(Call<List<SubshopAccountItem>> call, Response<List<SubshopAccountItem>> response) {
                if (swipeRefresh != null) swipeRefresh.setRefreshing(false);
                if (response.isSuccessful() && response.body() != null) {
                    adapter.update(response.body());
                } else {
                    Toast.makeText(ViewSubshopsActivity.this, "Failed to load subshops", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<List<SubshopAccountItem>> call, Throwable t) {
                if (swipeRefresh != null) swipeRefresh.setRefreshing(false);
                Toast.makeText(ViewSubshopsActivity.this, "Network error", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void confirmDelete(SubshopAccountItem item) {
        new AlertDialog.Builder(this)
                .setTitle("Delete Subshop")
                .setMessage("Delete subshop account for " + safe(item.getEmployeeName()) + "?")
                .setPositiveButton("Delete", (d, w) -> deleteSubshop(item))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void deleteSubshop(SubshopAccountItem item) {
        apiService.deleteSubshopAccount(item.getId(), businessId).enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                if (response.isSuccessful()) {
                    Toast.makeText(ViewSubshopsActivity.this, "Subshop deleted", Toast.LENGTH_SHORT).show();
                    loadSubshops();
                } else {
                    Toast.makeText(ViewSubshopsActivity.this, "Delete failed", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                Toast.makeText(ViewSubshopsActivity.this, "Network error", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private String safe(String s) { return s == null ? "" : s; }

    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return true;
    }
}
