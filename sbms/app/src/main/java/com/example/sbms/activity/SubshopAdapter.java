package com.example.sbms.activity;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import android.graphics.Color;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.sbms.R;
import com.example.sbms.model.SubshopAccountItem;

import java.util.ArrayList;
import java.util.List;

public class SubshopAdapter extends RecyclerView.Adapter<SubshopAdapter.VH> {

    public interface OnDeleteClick {
        void onDelete(SubshopAccountItem item);
    }

    private final List<SubshopAccountItem> items;
    private final List<SubshopAccountItem> allItems = new ArrayList<>();
    private final OnDeleteClick onDeleteClick;

    public SubshopAdapter(List<SubshopAccountItem> items, OnDeleteClick onDeleteClick) {
        this.items = items == null ? new ArrayList<>() : items;
        this.onDeleteClick = onDeleteClick;
    }

    public void update(List<SubshopAccountItem> newItems) {
        allItems.clear();
        if (newItems != null) allItems.addAll(newItems);
        items.clear();
        items.addAll(allItems);
        notifyDataSetChanged();
    }

    public void filter(String query) {
        String q = query == null ? "" : query.trim().toLowerCase();
        items.clear();
        if (q.isEmpty()) {
            items.addAll(allItems);
        } else {
            for (SubshopAccountItem item : allItems) {
                String name = safe(item.getEmployeeName()).toLowerCase();
                String email = safe(item.getEmployeeEmail()).toLowerCase();
                String location = safe(item.getShopLocation()).toLowerCase();
                if (name.contains(q) || email.contains(q) || location.contains(q)) {
                    items.add(item);
                }
            }
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_subshop_account, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        SubshopAccountItem item = items.get(position);
        holder.tvName.setText(safe(item.getEmployeeName()));
        holder.tvEmail.setText("Email: " + safe(item.getEmployeeEmail()));
        holder.tvLocation.setText("Location: " + safe(item.getShopLocation()));
        boolean active = "ACTIVE".equalsIgnoreCase(safe(item.getEmployeeStatus()));
        holder.tvStatus.setText(active ? "ACTIVE" : "INACTIVE");
        holder.tvStatus.setBackgroundColor(active ? Color.parseColor("#2E7D32") : Color.parseColor("#C62828"));
        holder.btnDelete.setOnClickListener(v -> {
            if (onDeleteClick != null) onDeleteClick.onDelete(item);
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    private String safe(String s) { return s == null ? "-" : s; }

    static class VH extends RecyclerView.ViewHolder {
        TextView tvName, tvEmail, tvLocation, tvStatus;
        Button btnDelete;

        VH(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvSubshopName);
            tvStatus = itemView.findViewById(R.id.tvSubshopStatus);
            tvEmail = itemView.findViewById(R.id.tvSubshopEmail);
            tvLocation = itemView.findViewById(R.id.tvSubshopLocation);
            btnDelete = itemView.findViewById(R.id.btnDeleteSubshop);
        }
    }
}
