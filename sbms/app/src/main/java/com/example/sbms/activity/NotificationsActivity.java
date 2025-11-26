package com.example.sbms.activity;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.sbms.R;
import com.example.sbms.data.SalesRepository;
import com.example.sbms.model.SaleRecord;

import java.util.List;

public class NotificationsActivity extends AppCompatActivity {
    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_notifications);

        RecyclerView rv = findViewById(R.id.rv_notifications);
        rv.setLayoutManager(new LinearLayoutManager(this));

        long businessId = getSharedPreferences("user_prefs", MODE_PRIVATE)
                .getLong("business_id", -1);

        List<SaleRecord> sales = new SalesRepository(this).getSalesForBusiness(businessId);
        rv.setAdapter(new NotificationsAdapter(sales));
    }

    // ---------------------- Adapter ----------------------
    static class NotificationsAdapter extends RecyclerView.Adapter<NotificationsAdapter.VH> {
        private final List<SaleRecord> data;
        NotificationsAdapter(List<SaleRecord> data) {
            this.data = data;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull android.view.ViewGroup parent, int viewType) {
            View v = android.view.LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_notification_sale, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int pos) {
            h.bind(data.get(pos));
        }

        @Override
        public int getItemCount() {
            return data != null ? data.size() : 0;
        }

        static class VH extends RecyclerView.ViewHolder {
            TextView tvTitle, tvSubtitle, tvTime;
            View btnOpenReceipt;

            VH(@NonNull View itemView) {
                super(itemView);
                tvTitle = itemView.findViewById(R.id.tv_title);
                tvSubtitle = itemView.findViewById(R.id.tv_subtitle);
                tvTime = itemView.findViewById(R.id.tv_time);
                btnOpenReceipt = itemView.findViewById(R.id.btn_open_receipt);
            }

            void bind(@NonNull SaleRecord s) {
                // Defensive null checks
                String customer = s.getCustomerName() != null ? s.getCustomerName() : "Unknown Customer";
                String product = s.getProductName() != null ? s.getProductName() : "Unknown Product";
                int qty = s.getQuantity() != null ? s.getQuantity() : 0;
                double amount = s.getAmountPaidKes() != null ? s.getAmountPaidKes() : 0.0;
                String category = s.getCategory() != null ? s.getCategory() : "Uncategorized";

                tvTitle.setText("Receipt for \"" + customer + "\"");
                tvSubtitle.setText(qty + " × " + product + " • KES " + String.format("%.2f", amount));

                // Handle possible null timestamp
                if (s.getTimestampMillis() != null) {
                    tvTime.setText(DateFormat.format("yyyy-MM-dd HH:mm", s.getTimestampMillis()));
                } else {
                    tvTime.setText("No timestamp");
                }

                // Open receipt details
                btnOpenReceipt.setOnClickListener(v -> {
                    Intent intent = new Intent(v.getContext(), ReceiptActivity.class);
                    intent.putExtra("product_name", product);
                    intent.putExtra("customer_name", customer);
                    intent.putExtra("quantity", qty);
                    intent.putExtra("amount_paid", String.format("%.2f", amount));
                    intent.putExtra("category", category);
                    v.getContext().startActivity(intent);
                });

                // Shortcut: click entire row
                itemView.setOnClickListener(v -> btnOpenReceipt.performClick());

                // Long-click: open saved receipt image if available
                if (s.getReceiptUriString() != null && !s.getReceiptUriString().isEmpty()) {
                    itemView.setOnLongClickListener(v -> {
                        try {
                            Intent viewIntent = new Intent(Intent.ACTION_VIEW);
                            viewIntent.setDataAndType(Uri.parse(s.getReceiptUriString()), "image/png");
                            viewIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                            v.getContext().startActivity(viewIntent);
                        } catch (Exception e) {
                            e.printStackTrace();
                        }
                        return true;
                    });
                } else {
                    itemView.setOnLongClickListener(null);
                }
            }
        }
    }
}
