package com.example.sbms.activity;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.example.sbms.R;
import com.example.sbms.api.ApiClient;
import com.example.sbms.api.ApiService;
import com.example.sbms.model.CommissionWithdrawal;
import com.example.sbms.utils.PreferencesManager;

import java.util.Calendar;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class SubshopCommissionsActivity extends AppCompatActivity {
    private ApiService apiService;
    private long businessId;
    private long employeeId;
    private int year;
    private int month;

    private TextView tvRate;
    private TextView tvSales;
    private TextView tvEarned;
    private TextView tvRequested;
    private TextView tvAvailable;
    private Button btnWithdraw;
    private View layoutPayoutOptions;
    private Button btnTransferMpesa;
    private Button btnTransferBank;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_subshop_commissions);

        PreferencesManager prefs = new PreferencesManager(this);
        businessId = getIntent().getLongExtra("business_id", prefs.getBusinessId());
        employeeId = getIntent().getLongExtra("employee_id", prefs.getSubshopEmployeeId());
        Calendar calendar = Calendar.getInstance();
        year = calendar.get(Calendar.YEAR);
        month = calendar.get(Calendar.MONTH) + 1;

        apiService = ApiClient.getRetrofitInstance().create(ApiService.class);
        tvRate = findViewById(R.id.tvCommissionRate);
        tvSales = findViewById(R.id.tvTotalSales);
        tvEarned = findViewById(R.id.tvCommissionEarnedValue);
        tvRequested = findViewById(R.id.tvRequestedWithdrawals);
        tvAvailable = findViewById(R.id.tvAvailableWithdrawal);
        btnWithdraw = findViewById(R.id.btnWithdrawNow);
        layoutPayoutOptions = findViewById(R.id.layoutPayoutOptions);
        btnTransferMpesa = findViewById(R.id.btnTransferMpesa);
        btnTransferBank = findViewById(R.id.btnTransferBank);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(getString(R.string.my_commission));
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        btnWithdraw.setOnClickListener(v -> requestWithdrawal());
        btnTransferMpesa.setOnClickListener(v -> Toast.makeText(this, getString(R.string.feature_coming_soon), Toast.LENGTH_SHORT).show());
        btnTransferBank.setOnClickListener(v -> Toast.makeText(this, getString(R.string.feature_coming_soon), Toast.LENGTH_SHORT).show());
        loadSummary();
        loadWithdrawalState();
    }

    private void loadSummary() {
        apiService.getCommissionSummary(businessId, employeeId, year, month)
                .enqueue(new Callback<Map<String, Object>>() {
                    @Override
                    public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                        if (!response.isSuccessful() || response.body() == null) {
                            Toast.makeText(SubshopCommissionsActivity.this, getString(R.string.error_network), Toast.LENGTH_SHORT).show();
                            return;
                        }
                        Map<String, Object> body = response.body();
                        double rate = asDouble(body.get("commissionRate"));
                        double totalSales = asDouble(body.get("totalSales"));
                        double earned = asDouble(body.get("earnedCommission"));
                        double requested = asDouble(body.get("requestedWithdrawals"));
                        double available = asDouble(body.get("availableToWithdraw"));

                        tvRate.setText(String.format("Rate: %.0f%%", rate * 100));
                        tvSales.setText(String.format("KES %.2f", totalSales));
                        tvEarned.setText(String.format("KES %.2f", earned));
                        tvRequested.setText(String.format("KES %.2f", requested));
                        tvAvailable.setText(String.format("KES %.2f", available));
                        btnWithdraw.setEnabled(available > 0);
                    }

                    @Override
                    public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                        Toast.makeText(SubshopCommissionsActivity.this, getString(R.string.error_network), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void requestWithdrawal() {
        double available = parseMoney(tvAvailable.getText().toString());
        if (available <= 0) {
            Toast.makeText(this, getString(R.string.withdraw_coming_soon), Toast.LENGTH_SHORT).show();
            return;
        }
        CommissionWithdrawal request = new CommissionWithdrawal();
        request.setBusinessId(businessId);
        request.setEmployeeId(employeeId);
        request.setAmount(available);
        request.setYearValue(year);
        request.setMonthValue(month);

        apiService.requestCommissionWithdrawal(request).enqueue(new Callback<CommissionWithdrawal>() {
            @Override
            public void onResponse(Call<CommissionWithdrawal> call, Response<CommissionWithdrawal> response) {
                if (response.isSuccessful()) {
                    Toast.makeText(SubshopCommissionsActivity.this, "Withdrawal request submitted", Toast.LENGTH_SHORT).show();
                    loadSummary();
                    loadWithdrawalState();
                } else {
                    Toast.makeText(SubshopCommissionsActivity.this, getString(R.string.error_generic), Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<CommissionWithdrawal> call, Throwable t) {
                Toast.makeText(SubshopCommissionsActivity.this, getString(R.string.error_network), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void loadWithdrawalState() {
        apiService.getCommissionWithdrawals(businessId, employeeId).enqueue(new Callback<java.util.List<CommissionWithdrawal>>() {
            @Override
            public void onResponse(Call<java.util.List<CommissionWithdrawal>> call, Response<java.util.List<CommissionWithdrawal>> response) {
                boolean hasPaid = false;
                if (response.isSuccessful() && response.body() != null) {
                    for (CommissionWithdrawal w : response.body()) {
                        if ("PAID".equalsIgnoreCase(w.getStatus())) {
                            hasPaid = true;
                            break;
                        }
                    }
                }
                layoutPayoutOptions.setVisibility(hasPaid ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onFailure(Call<java.util.List<CommissionWithdrawal>> call, Throwable t) {
                layoutPayoutOptions.setVisibility(View.GONE);
            }
        });
    }

    private double asDouble(Object value) {
        if (value instanceof Number) return ((Number) value).doubleValue();
        try { return Double.parseDouble(String.valueOf(value)); } catch (Exception ignored) { return 0; }
    }

    private double parseMoney(String text) {
        try { return Double.parseDouble(text.replace("KES", "").trim()); } catch (Exception ignored) { return 0; }
    }

    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return true;
    }
}
