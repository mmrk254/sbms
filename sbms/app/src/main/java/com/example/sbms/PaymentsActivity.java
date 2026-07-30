package com.example.sbms;

import android.content.Context;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.sbms.adapter.PaymentAdapter;
import com.example.sbms.api.ApiClient;
import com.example.sbms.api.ApiService;
import com.example.sbms.model.Payment;
import com.example.sbms.utils.LanguageHelper;
import com.example.sbms.utils.PreferencesManager;
import com.example.sbms.utils.ThemeHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Displays all payments for the business.
 * Payments are recorded automatically:
 *   - Cash sales   → backend creates a Payment record when the sale is saved.
 *   - M-Pesa sales → backend creates a Payment record when the STK callback
 *                    arrives with ResultCode = 0.
 * The manual "add payment" button has been intentionally removed.
 */
public class PaymentsActivity extends AppCompatActivity {

    private static final String TAG = "PaymentsActivity";

    private RecyclerView    recyclerViewPayments;
    private PaymentAdapter  paymentAdapter;
    private TextView        tvTotalPayments, tvNoPayments;
    private PreferencesManager prefsManager;
    private ApiService      apiService;
    private Long            businessId;

    @Override
    protected void attachBaseContext(Context newBase) {
        PreferencesManager prefs = new PreferencesManager(newBase);
        super.attachBaseContext(LanguageHelper.setLocale(newBase, prefs.getLanguage()));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        prefsManager = new PreferencesManager(this);
        ThemeHelper.applyTheme(prefsManager.getTheme());
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_payments);

        businessId = getIntent().getLongExtra("business_id", -1L);
        if (businessId == -1L) businessId = prefsManager.getBusinessId();

        Log.d(TAG, "Business ID: " + businessId);

        initializeViews();
        setupToolbar();
        setupRecyclerView();

        apiService = ApiClient.getRetrofitInstance().create(ApiService.class);

        loadPayments();
        loadTotalPayments();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Refresh whenever we return to this screen (e.g. after a sale)
        loadPayments();
        loadTotalPayments();
    }

    private void initializeViews() {
        recyclerViewPayments = findViewById(R.id.recyclerViewPayments);
        tvTotalPayments      = findViewById(R.id.tvTotalPayments);
        tvNoPayments         = findViewById(R.id.tvNoPayments);
        // fabAddPayment intentionally not bound — it no longer exists in the layout
    }

    private void setupToolbar() {
        Toolbar toolbar = findViewById(R.id.toolbar);
        if (toolbar != null) setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(R.string.payments);
        }
    }

    private void setupRecyclerView() {
        paymentAdapter = new PaymentAdapter(this, new ArrayList<>(), this::deletePayment);
        recyclerViewPayments.setLayoutManager(new LinearLayoutManager(this));
        recyclerViewPayments.setAdapter(paymentAdapter);
    }

    private void loadPayments() {
        if (businessId == null || businessId == -1L) {
            Toast.makeText(this, "Business ID not found", Toast.LENGTH_SHORT).show();
            return;
        }

        apiService.getAllPayments(businessId).enqueue(new Callback<List<Payment>>() {
            @Override
            public void onResponse(Call<List<Payment>> call, Response<List<Payment>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    List<Payment> payments = response.body();
                    Log.d(TAG, "Loaded " + payments.size() + " payments");
                    if (payments.isEmpty()) {
                        tvNoPayments.setVisibility(View.VISIBLE);
                        recyclerViewPayments.setVisibility(View.GONE);
                    } else {
                        tvNoPayments.setVisibility(View.GONE);
                        recyclerViewPayments.setVisibility(View.VISIBLE);
                        paymentAdapter.updateData(payments);
                    }
                } else {
                    Log.e(TAG, "Error loading payments: " + response.code());
                    Toast.makeText(PaymentsActivity.this,
                            getString(R.string.error_loading_payments), Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<List<Payment>> call, Throwable t) {
                Log.e(TAG, "Network error loading payments", t);
                Toast.makeText(PaymentsActivity.this,
                        getString(R.string.error_network), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void loadTotalPayments() {
        if (businessId == null || businessId == -1L) return;

        apiService.getTotalPayments(businessId).enqueue(new Callback<Map<String, Double>>() {
            @Override
            public void onResponse(Call<Map<String, Double>> call,
                                   Response<Map<String, Double>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    Double total = response.body().get("totalPayments");
                    tvTotalPayments.setText(
                            String.format("KES %.2f", total != null ? total : 0.0));
                }
            }

            @Override
            public void onFailure(Call<Map<String, Double>> call, Throwable t) {
                Log.e(TAG, "Error loading total payments", t);
            }
        });
    }

    private void deletePayment(Payment payment) {
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(getString(R.string.confirm_delete))
                .setMessage(getString(R.string.confirm_delete_payment))
                .setPositiveButton(getString(R.string.delete), (d, which) ->
                        apiService.deletePayment(payment.getId()).enqueue(new Callback<Void>() {
                            @Override
                            public void onResponse(Call<Void> call, Response<Void> response) {
                                if (response.isSuccessful()) {
                                    Toast.makeText(PaymentsActivity.this,
                                            getString(R.string.payment_deleted),
                                            Toast.LENGTH_SHORT).show();
                                    loadPayments();
                                    loadTotalPayments();
                                } else {
                                    Toast.makeText(PaymentsActivity.this,
                                            getString(R.string.error_deleting_payment),
                                            Toast.LENGTH_SHORT).show();
                                }
                            }

                            @Override
                            public void onFailure(Call<Void> call, Throwable t) {
                                Toast.makeText(PaymentsActivity.this,
                                        getString(R.string.error_network),
                                        Toast.LENGTH_SHORT).show();
                            }
                        }))
                .setNegativeButton(getString(R.string.cancel), null)
                .show();
    }

    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return true;
    }
}