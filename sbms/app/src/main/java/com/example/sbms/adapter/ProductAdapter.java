package com.example.sbms.adapter;

import android.content.Context;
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
import java.util.List;

public class ProductAdapter extends RecyclerView.Adapter<ProductAdapter.ProductViewHolder> {
    private List<Product> products;
    private Context context;
    private OnProductClickListener listener;

    public interface OnProductClickListener {
        void onProductClick(Product product);
        void onProductLongClick(Product product);
    }

    public ProductAdapter(Context context, List<Product> products) {
        this.context = context;
        this.products = products;
    }

    public void setOnProductClickListener(OnProductClickListener listener) {
        this.listener = listener;
    }

    @NonNull
    @Override
    public ProductViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_product, parent, false);
        return new ProductViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ProductViewHolder holder, int position) {
        Product product = products.get(position);
        holder.bind(product);
    }

    @Override
    public int getItemCount() {
        return products.size();
    }

    public void updateProducts(List<Product> newProducts) {
        this.products = newProducts;
        notifyDataSetChanged();
    }

    class ProductViewHolder extends RecyclerView.ViewHolder {
        TextView nameText, priceText, stockText, categoryText;
        ImageView productImage, lowStockIndicator;

        ProductViewHolder(@NonNull View itemView) {
            super(itemView);
            nameText = itemView.findViewById(R.id.tv_product_name);
            priceText = itemView.findViewById(R.id.tv_product_price);
            stockText = itemView.findViewById(R.id.tv_product_stock);
            categoryText = itemView.findViewById(R.id.tv_product_category);
            productImage = itemView.findViewById(R.id.iv_product_image);
            lowStockIndicator = itemView.findViewById(R.id.iv_low_stock_indicator);
        }

        void bind(Product product) {
            nameText.setText(product.getName());
            priceText.setText("KSh " + product.getPrice().toString());
            stockText.setText("Stock: " + product.getStock());
            categoryText.setText(product.getCategory());

            // Show low stock indicator
            if (product.isLowStock()) {
                lowStockIndicator.setVisibility(View.VISIBLE);
                stockText.setTextColor(context.getResources().getColor(R.color.red));
            } else {
                lowStockIndicator.setVisibility(View.GONE);
                stockText.setTextColor(context.getResources().getColor(R.color.black));
            }

            // Load product image
            if (product.getImagePath() != null && !product.getImagePath().isEmpty()) {
                Glide.with(context)
                        .load(product.getImagePath())
                        .placeholder(R.drawable.ic_product_placeholder)
                        .into(productImage);
            } else {
                productImage.setImageResource(R.drawable.ic_product_placeholder);
            }

            // Click listeners
            itemView.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onProductClick(product);
                }
            });

            itemView.setOnLongClickListener(v -> {
                if (listener != null) {
                    listener.onProductLongClick(product);
                }
                return true;
            });
        }
    }
}
