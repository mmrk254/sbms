package com.example.sbms.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.sbms.R;
import com.example.sbms.model.Payment;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class PaymentAdapter extends RecyclerView.Adapter<PaymentAdapter.PaymentViewHolder> {

    private Context context;
    private List<Payment> payments;
    private OnPaymentDeleteListener deleteListener;

    public interface OnPaymentDeleteListener {
        void onDelete(Payment payment);
    }

    public PaymentAdapter(Context context, List<Payment> payments, OnPaymentDeleteListener deleteListener) {
        this.context = context;
        this.payments = payments;
        this.deleteListener = deleteListener;
    }

    @NonNull
    @Override
    public PaymentViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_payment, parent, false);
        return new PaymentViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull PaymentViewHolder holder, int position) {
        Payment payment = payments.get(position);

        holder.tvCustomerName.setText(payment.getCustomerName());
        holder.tvAmount.setText(String.format("KES %.2f", payment.getAmount()));
        holder.tvPaymentMethod.setText(payment.getPaymentMethod());
        String ref = payment.getReferenceNumber();
        holder.tvReference.setText((ref == null || ref.trim().isEmpty()) ? "Ref: -" : "Ref: " + ref);

        // Format date
        String formattedDate = formatDate(payment.getPaymentDate());
        holder.tvPaymentDate.setText(formattedDate);

        // Set method badge color
        if ("Mpesa".equalsIgnoreCase(payment.getPaymentMethod()) ||
                "M-Pesa".equalsIgnoreCase(payment.getPaymentMethod())) {
            holder.tvPaymentMethod.setBackgroundResource(R.drawable.badge_mpesa);
        } else {
            holder.tvPaymentMethod.setBackgroundResource(R.drawable.badge_cash);
        }

        holder.btnDelete.setOnClickListener(v -> {
            if (deleteListener != null) {
                deleteListener.onDelete(payment);
            }
        });
    }

    @Override
    public int getItemCount() {
        return payments.size();
    }

    public void updateData(List<Payment> newPayments) {
        this.payments = newPayments;
        notifyDataSetChanged();
    }

    private String formatDate(String dateString) {
        if (dateString == null || dateString.isEmpty()) {
            return "";
        }

        try {
            // Try parsing ISO 8601 format
            SimpleDateFormat inputFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault());
            SimpleDateFormat outputFormat = new SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault());
            Date date = inputFormat.parse(dateString);
            return date != null ? outputFormat.format(date) : dateString;
        } catch (ParseException e) {
            // If parsing fails, return the original string
            return dateString;
        }
    }

    static class PaymentViewHolder extends RecyclerView.ViewHolder {
        TextView tvCustomerName, tvAmount, tvPaymentMethod, tvPaymentDate, tvReference;
        ImageButton btnDelete;

        public PaymentViewHolder(@NonNull View itemView) {
            super(itemView);
            tvCustomerName = itemView.findViewById(R.id.tvCustomerName);
            tvAmount = itemView.findViewById(R.id.tvAmount);
            tvPaymentMethod = itemView.findViewById(R.id.tvPaymentMethod);
            tvPaymentDate = itemView.findViewById(R.id.tvPaymentDate);
            tvReference = itemView.findViewById(R.id.tvReference);
            btnDelete = itemView.findViewById(R.id.btnDelete);
        }
    }
}