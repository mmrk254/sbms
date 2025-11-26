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
import com.example.sbms.model.Expense;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class ExpenseAdapter extends RecyclerView.Adapter<ExpenseAdapter.ExpenseViewHolder> {

    private Context context;
    private List<Expense> expenses;
    private OnExpenseDeleteListener deleteListener;

    public interface OnExpenseDeleteListener {
        void onDelete(Expense expense);
    }

    public ExpenseAdapter(Context context, List<Expense> expenses, OnExpenseDeleteListener deleteListener) {
        this.context = context;
        this.expenses = expenses;
        this.deleteListener = deleteListener;
    }

    @NonNull
    @Override
    public ExpenseViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_expense, parent, false);
        return new ExpenseViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ExpenseViewHolder holder, int position) {
        Expense expense = expenses.get(position);

        holder.tvCategory.setText(expense.getCategory());
        holder.tvDescription.setText(expense.getDescription());
        holder.tvAmount.setText(String.format("KES %.2f", expense.getAmount()));

        // Format date
        String formattedDate = formatDate(expense.getExpenseDate());
        holder.tvExpenseDate.setText(formattedDate);

        // Set category color
        setCategoryColor(holder.tvCategory, expense.getCategory());

        holder.btnDelete.setOnClickListener(v -> {
            if (deleteListener != null) {
                deleteListener.onDelete(expense);
            }
        });
    }

    @Override
    public int getItemCount() {
        return expenses.size();
    }

    public void updateData(List<Expense> newExpenses) {
        this.expenses = newExpenses;
        notifyDataSetChanged();
    }

    private void setCategoryColor(TextView textView, String category) {
        switch (category) {
            case "Salary":
                textView.setBackgroundResource(R.drawable.badge_salary);
                break;
            case "Renovation":
                textView.setBackgroundResource(R.drawable.badge_renovation);
                break;
            case "Utilities":
                textView.setBackgroundResource(R.drawable.badge_utilities);
                break;
            case "Rent":
                textView.setBackgroundResource(R.drawable.badge_rent);
                break;
            case "Other":
            default:
                textView.setBackgroundResource(R.drawable.badge_other);
                break;
        }
    }

    private String formatDate(String dateString) {
        if (dateString == null) return "";

        try {
            SimpleDateFormat inputFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault());
            SimpleDateFormat outputFormat = new SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault());
            Date date = inputFormat.parse(dateString);
            return outputFormat.format(date);
        } catch (ParseException e) {
            return dateString;
        }
    }

    static class ExpenseViewHolder extends RecyclerView.ViewHolder {
        TextView tvCategory, tvDescription, tvAmount, tvExpenseDate;
        ImageButton btnDelete;

        public ExpenseViewHolder(@NonNull View itemView) {
            super(itemView);
            tvCategory = itemView.findViewById(R.id.tvCategory);
            tvDescription = itemView.findViewById(R.id.tvDescription);
            tvAmount = itemView.findViewById(R.id.tvAmount);
            tvExpenseDate = itemView.findViewById(R.id.tvExpenseDate);
            btnDelete = itemView.findViewById(R.id.btnDelete);
        }
    }
}