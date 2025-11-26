package com.example.sbms.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.sbms.R;
import com.example.sbms.model.BusinessStats;

import java.util.List;

public class TopBusinessAdapter extends RecyclerView.Adapter<TopBusinessAdapter.BusinessViewHolder> {

    private Context context;
    private List<BusinessStats> businesses;

    public TopBusinessAdapter(Context context, List<BusinessStats> businesses) {
        this.context = context;
        this.businesses = businesses;
    }

    @NonNull
    @Override
    public BusinessViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_top_business, parent, false);
        return new BusinessViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull BusinessViewHolder holder, int position) {
        BusinessStats business = businesses.get(position);

        // Set rank
        holder.tvRank.setText(String.valueOf(position + 1));

        // Set business name (bold)
        holder.tvBusinessName.setText(business.getBusinessName());

        // Set owner name
        holder.tvOwnerName.setText(business.getOwnerName());

        // Set total sales
        holder.tvTotalSales.setText(String.format("KES %.2f", business.getTotalSales()));

        // Set rank badge color based on position
        switch (position) {
            case 0: // 1st place - Gold
                holder.tvRank.setBackgroundResource(R.drawable.badge_rank_1);
                break;
            case 1: // 2nd place - Silver
                holder.tvRank.setBackgroundResource(R.drawable.badge_rank_2);
                break;
            case 2: // 3rd place - Bronze
                holder.tvRank.setBackgroundResource(R.drawable.badge_rank_3);
                break;
            default: // Others - use badge_other or a gray badge
                holder.tvRank.setBackgroundResource(R.drawable.badge_other);
                break;
        }
    }

    @Override
    public int getItemCount() {
        return businesses.size();
    }

    public void updateData(List<BusinessStats> newBusinesses) {
        this.businesses = newBusinesses;
        notifyDataSetChanged();
    }

    static class BusinessViewHolder extends RecyclerView.ViewHolder {
        TextView tvRank, tvBusinessName, tvOwnerName, tvTotalSales;

        public BusinessViewHolder(@NonNull View itemView) {
            super(itemView);
            tvRank = itemView.findViewById(R.id.tvRank);
            tvBusinessName = itemView.findViewById(R.id.tvBusinessName);
            tvOwnerName = itemView.findViewById(R.id.tvOwnerName);
            tvTotalSales = itemView.findViewById(R.id.tvTotalSales);
        }
    }
}