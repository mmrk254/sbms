package com.example.sbms;

import android.app.Dialog;
import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.sbms.adapter.PaymentAdapter;
import com.example.sbms.api.ApiClient;
import com.example.sbms.api.ApiService;
import com.example.sbms.model.Payment;
import com.example.sbms.utils.LanguageHelper;
import com.example.sbms.utils.PreferencesManager;
import com.example.sbms.utils.ThemeHelper;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class PaymentsActivity extends AppCompatActivity {

    private RecyclerView recyclerViewPayments;
    private PaymentAdapter paymentAdapter;
    private TextView tvTotalPayments, tvNoPayments;
    private FloatingActionButton fabAddPayment;
    private PreferencesManager prefsManager;
    private ApiService apiService;
    private Long businessId;

    @Override
    protected void attachBaseContext(Context newBase) {
        PreferencesManager prefs = new PreferencesManager(newBase);
        String language = prefs.getLanguage();
        Context context = LanguageHelper.setLocale(newBase, language);
        super.attachBaseContext(context);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        prefsManager = new PreferencesManager(this);
        ThemeHelper.applyTheme(prefsManager.getTheme());
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_payments);

        // Initialize
        initializeViews();
        setupRecyclerView();

        businessId = prefsManager.getBusinessId();
        apiService = ApiClient.getRetrofitInstance().create(ApiService.class);

        // Load data
        loadPayments();
        loadTotalPayments();

        // Set up FAB
        fabAddPayment.setOnClickListener(v -> showAddPaymentDialog());
    }

    private void initializeViews() {
        recyclerViewPayments = findViewById(R.id.recyclerViewPayments);
        tvTotalPayments = findViewById(R.id.tvTotalPayments);
        tvNoPayments = findViewById(R.id.tvNoPayments);
        fabAddPayment = findViewById(R.id.fabAddPayment);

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
        apiService.getAllPayments(businessId).enqueue(new Callback<List<Payment>>() {
            @Override
            public void onResponse(Call<List<Payment>> call, Response<List<Payment>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    List<Payment> payments = response.body();
                    if (payments.isEmpty()) {
                        tvNoPayments.setVisibility(View.VISIBLE);
                        recyclerViewPayments.setVisibility(View.GONE);
                    } else {
                        tvNoPayments.setVisibility(View.GONE);
                        recyclerViewPayments.setVisibility(View.VISIBLE);
                        paymentAdapter.updateData(payments);
                    }
                } else {
                    Toast.makeText(PaymentsActivity.this,
                            getString(R.string.error_loading_payments),
                            Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<List<Payment>> call, Throwable t) {
                Toast.makeText(PaymentsActivity.this,
                        getString(R.string.error_network) + ": " + t.getMessage(),
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void loadTotalPayments() {
        apiService.getTotalPayments(businessId).enqueue(new Callback<Map<String, Double>>() {
            @Override
            public void onResponse(Call<Map<String, Double>> call, Response<Map<String, Double>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    Double total = response.body().get("totalPayments");
                    if (total != null) {
                        tvTotalPayments.setText(String.format("KES %.2f", total));
                    }
                }
            }

            @Override
            public void onFailure(Call<Map<String, Double>> call, Throwable t) {
                // Handle silently
            }
        });
    }

    private void showAddPaymentDialog() {
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_add_payment);
        dialog.setCancelable(true);

        EditText etCustomerName = dialog.findViewById(R.id.etCustomerName);
        EditText etAmount = dialog.findViewById(R.id.etAmount);
        RadioGroup rgPaymentMethod = dialog.findViewById(R.id.rgPaymentMethod);
        Button btnSave = dialog.findViewById(R.id.btnSave);
        Button btnCancel = dialog.findViewById(R.id.btnCancel);

        btnCancel.setOnClickListener(v -> dialog.dismiss());

        btnSave.setOnClickListener(v -> {
            String customerName = etCustomerName.getText().toString().trim();
            String amountStr = etAmount.getText().toString().trim();

            if (customerName.isEmpty()) {
                etCustomerName.setError(getString(R.string.error_customer_name_required));
                return;
            }

            if (amountStr.isEmpty()) {
                etAmount.setError(getString(R.string.error_amount_required));
                return;
            }

            double amount;
            try {
                amount = Double.parseDouble(amountStr);
                if (amount <= 0) {
                    etAmount.setError(getString(R.string.error_amount_positive));
                    return;
                }
            } catch (NumberFormatException e) {
                etAmount.setError(getString(R.string.error_invalid_amount));
                return;
            }

            int selectedId = rgPaymentMethod.getCheckedRadioButtonId();
            RadioButton selectedRadio = dialog.findViewById(selectedId);
            String paymentMethod = selectedRadio.getText().toString();

            // Create payment
            Payment payment = new Payment(customerName, amount, paymentMethod);
            createPayment(payment);
            dialog.dismiss();
        });

        dialog.show();
    }

    private void createPayment(Payment payment) {
        apiService.createPayment(businessId, payment).enqueue(new Callback<Payment>() {
            @Override
            public void onResponse(Call<Payment> call, Response<Payment> response) {
                if (response.isSuccessful()) {
                    Toast.makeText(PaymentsActivity.this,
                            getString(R.string.payment_added_successfully),
                            Toast.LENGTH_SHORT).show();
                    loadPayments();
                    loadTotalPayments();
                } else {
                    Toast.makeText(PaymentsActivity.this,
                            getString(R.string.error_adding_payment),
                            Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<Payment> call, Throwable t) {
                Toast.makeText(PaymentsActivity.this,
                        getString(R.string.error_network) + ": " + t.getMessage(),
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void deletePayment(Payment payment) {
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(R.string.confirm_delete)
                .setMessage(R.string.confirm_delete_payment)
                .setPositiveButton(R.string.delete, (dialog, which) -> {
                    apiService.deletePayment(payment.getId()).enqueue(new Callback<Void>() {
                        @Override
                        public void onResponse(Call<Void> call, Response<Void> response) {
                            if (response.isSuccessful()) {
                                Toast.makeText(PaymentsActivity.this,
                                        getString(R.string.payment_deleted),
                                        Toast.LENGTH_SHORT).show();
                                loadPayments();
                                loadTotalPayments();
                            }
                        }

                        @Override
                        public void onFailure(Call<Void> call, Throwable t) {
                            Toast.makeText(PaymentsActivity.this,
                                    getString(R.string.error_deleting_payment),
                                    Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return true;
    }
}