package com.example.sbms.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.sbms.R;
import com.example.sbms.model.Product;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class InventoryAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    public interface OnSellClickListener {
        void onSellClicked(@NonNull Product product);

        void performSale(Product product, String customer, int qty, BigDecimal amount, String paymentMethod, boolean paid, String referenceNumber);
    }

    public static class Section {
        public final String title;
        public final List<Product> products;
        public Section(String title, List<Product> products) {
            this.title = title;
            this.products = products;
        }
    }

    private static final int TYPE_SECTION = 0;
    private static final int TYPE_ITEM = 1;

    private final List<Object> items = new ArrayList<>();
    private final OnSellClickListener listener;

    public InventoryAdapter(@NonNull List<Section> sections, @NonNull OnSellClickListener listener) {
        this.listener = listener;
        setSections(sections);
    }

    public void updateSections(@NonNull List<Section> sections) {
        setSections(sections);
        notifyDataSetChanged();
    }

    private void setSections(@NonNull List<Section> sections) {
        items.clear();
        for (Section s : sections) {
            items.add(s.title);
            items.addAll(s.products);
        }
    }

    @Override
    public int getItemViewType(int position) {
        return (items.get(position) instanceof String) ? TYPE_SECTION : TYPE_ITEM;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_SECTION) {
            View view = inflater.inflate(R.layout.item_inventory_category, parent, false);
            return new SectionViewHolder(view);
        } else {
            View view = inflater.inflate(R.layout.item_inventory_product, parent, false);
            return new ProductViewHolder(view, listener);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        if (getItemViewType(position) == TYPE_SECTION) {
            ((SectionViewHolder) holder).bind((String) items.get(position));
        } else {
            ((ProductViewHolder) holder).bind((Product) items.get(position));
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class SectionViewHolder extends RecyclerView.ViewHolder {
        private final TextView tvTitle;
        SectionViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTitle = itemView.findViewById(R.id.tv_category_title);
        }
        void bind(@NonNull String title) {
            tvTitle.setText(title);
        }
    }

    static class ProductViewHolder extends RecyclerView.ViewHolder {
        private final ImageView ivProduct;
        private final TextView tvName;
        private final TextView tvStockPrice;
        private final View btnSell;
        private Product current;

        ProductViewHolder(@NonNull View itemView, @NonNull OnSellClickListener listener) {
            super(itemView);
            ivProduct = itemView.findViewById(R.id.iv_product);
            tvName = itemView.findViewById(R.id.tv_name);
            tvStockPrice = itemView.findViewById(R.id.tv_stock_price);
            btnSell = itemView.findViewById(R.id.btn_sell);
            btnSell.setOnClickListener(v -> {
                if (current != null) listener.onSellClicked(current);
            });
        }

        void bind(@NonNull Product product) {
            this.current = product;
            tvName.setText(product.getName());
            String priceStr = product.getPrice() != null ? product.getPrice().toPlainString() : "0.00";
            int stock = product.getStock() != null ? product.getStock() : 0;
            tvStockPrice.setText("Stock: " + stock + "  •  KES " + priceStr);

            if (product.getImagePath() != null && !product.getImagePath().isEmpty()) {
                Glide.with(itemView.getContext())
                        .load(product.getImagePath())
                        .placeholder(R.drawable.ic_product_placeholder)
                        .into(ivProduct);
            } else {
                ivProduct.setImageResource(R.drawable.ic_product_placeholder);
            }
        }
    }
}