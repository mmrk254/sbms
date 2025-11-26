package com.example.sbms.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.example.sbms.R;
import com.example.sbms.model.Employee;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class EmployeeAdapter extends RecyclerView.Adapter<EmployeeAdapter.EmployeeViewHolder> {

    private List<Employee> employees = new ArrayList<>();
    private OnEmployeeClickListener listener;

    public interface OnEmployeeClickListener {
        void onEmployeeClick(Employee employee);
        void onEmployeeEdit(Employee employee);
        void onEmployeeDelete(Employee employee);
    }

    public EmployeeAdapter(OnEmployeeClickListener listener) {
        this.listener = listener;
    }

    public void setEmployees(List<Employee> employees) {
        this.employees = employees != null ? employees : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public EmployeeViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_employee, parent, false);
        return new EmployeeViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull EmployeeViewHolder holder, int position) {
        Employee employee = employees.get(position);
        holder.bind(employee, listener);
    }

    @Override
    public int getItemCount() {
        return employees.size();
    }

    static class EmployeeViewHolder extends RecyclerView.ViewHolder {
        private TextView tvName, tvPosition, tvPhone, tvSalary, tvStatus;
        private View btnEdit, btnDelete;

        public EmployeeViewHolder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvEmployeeName);
            tvPosition = itemView.findViewById(R.id.tvEmployeePosition);
            tvPhone = itemView.findViewById(R.id.tvEmployeePhone);
            tvSalary = itemView.findViewById(R.id.tvEmployeeSalary);
            tvStatus = itemView.findViewById(R.id.tvEmployeeStatus);
            btnEdit = itemView.findViewById(R.id.btnEditEmployee);
            btnDelete = itemView.findViewById(R.id.btnDeleteEmployee);
        }

        public void bind(Employee employee, OnEmployeeClickListener listener) {
            tvName.setText(employee.getFullName());
            tvPosition.setText(employee.getPosition() != null ? employee.getPosition() : "No Position");
            tvPhone.setText(employee.getPhone() != null ? employee.getPhone() : "No Phone");

            // Format salary
            if (employee.getSalary() != null) {
                try {
                    double salary = Double.parseDouble(employee.getSalary());
                    NumberFormat formatter = NumberFormat.getCurrencyInstance(new Locale("en", "KE"));
                    tvSalary.setText(formatter.format(salary));
                } catch (Exception e) {
                    tvSalary.setText("KES " + employee.getSalary());
                }
            } else {
                tvSalary.setText("KES 0.00");
            }

            // Status badge
            tvStatus.setText(employee.getStatus());
            if ("Active".equals(employee.getStatus())) {
                tvStatus.setBackgroundResource(R.drawable.bg_status_active);
            } else {
                tvStatus.setBackgroundResource(R.drawable.bg_status_inactive);
            }

            itemView.setOnClickListener(v -> {
                if (listener != null) listener.onEmployeeClick(employee);
            });

            btnEdit.setOnClickListener(v -> {
                if (listener != null) listener.onEmployeeEdit(employee);
            });

            btnDelete.setOnClickListener(v -> {
                if (listener != null) listener.onEmployeeDelete(employee);
            });
        }
    }
}