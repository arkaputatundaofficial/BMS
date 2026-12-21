package dev.arkaputatunda.bms.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import dev.arkaputatunda.bms.R;
import dev.arkaputatunda.bms.models.Product;

public class ProductAdapter extends RecyclerView.Adapter<ProductAdapter.ProductViewHolder> {

    public interface OnProductClickListener {
        void onProductClick(Product product);
    }

    public interface OnProductActionListener {
        void onStockChanged(Product product, int newStock, int position);
    }

    private final List<Product> products = new ArrayList<>();
    private OnProductClickListener listener;
    private OnProductActionListener actionListener;

    public void setProducts(List<Product> items) {
        products.clear();
        if (items != null) {
            products.addAll(items);
        }
        notifyDataSetChanged();
    }

    public void setOnProductClickListener(OnProductClickListener listener) {
        this.listener = listener;
    }

    public void setOnProductActionListener(OnProductActionListener actionListener) {
        this.actionListener = actionListener;
    }

    @NonNull
    @Override
    public ProductViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_catalogue, parent, false);
        return new ProductViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ProductViewHolder holder, int position) {
        holder.bind(products.get(position));
    }

    @Override
    public int getItemCount() {
        return products.size();
    }

    class ProductViewHolder extends RecyclerView.ViewHolder {

        private final TextView tvName;
        private final TextView tvPrice;
        private final TextView tvMeta;
        private final TextView tvExpiredBadge;
        private final View ivOptions;
        private final View llStockControls;
        private final View btnMinus;
        private final View btnPlus;
        private final TextView tvCurrentStock;
        private final com.google.android.material.card.MaterialCardView cardView;

        ProductViewHolder(@NonNull View itemView) {
            super(itemView);
            cardView = itemView instanceof com.google.android.material.card.MaterialCardView ? (com.google.android.material.card.MaterialCardView) itemView : null;
            tvName = itemView.findViewById(R.id.tvName);
            tvPrice = itemView.findViewById(R.id.tvPrice);
            tvMeta = itemView.findViewById(R.id.tvMeta);
            tvExpiredBadge = itemView.findViewById(R.id.tvExpiredBadge);
            ivOptions = itemView.findViewById(R.id.ivOptions);
            llStockControls = itemView.findViewById(R.id.llStockControls);
            btnMinus = itemView.findViewById(R.id.btnMinus);
            btnPlus = itemView.findViewById(R.id.btnPlus);
            tvCurrentStock = itemView.findViewById(R.id.tvCurrentStock);
        }

        void bind(Product product) {
            tvName.setText(product.getDisplayName());
            tvPrice.setText(product.getFormattedPrice());
            
            if (product.getSku() != null && !product.getSku().isEmpty()) {
                tvMeta.setVisibility(View.VISIBLE);
                tvMeta.setText("SKU: " + product.getSku());
            } else {
                tvMeta.setVisibility(View.GONE);
            }

            if (product.isExpired()) {
                if (tvExpiredBadge != null) {
                    tvExpiredBadge.setVisibility(View.VISIBLE);
                    String formattedExpiry = product.getFormattedExpiryDate();
                    tvExpiredBadge.setText(formattedExpiry.isEmpty() ? "EXPIRED" : "EXPIRED • " + formattedExpiry);
                }
                if (cardView != null) {
                    cardView.setStrokeColor(android.graphics.Color.parseColor("#EF4444"));
                    cardView.setStrokeWidth((int) (2 * itemView.getResources().getDisplayMetrics().density));
                }
            } else {
                if (tvExpiredBadge != null) {
                    tvExpiredBadge.setVisibility(View.GONE);
                }
                if (cardView != null) {
                    cardView.setStrokeWidth(0);
                }
            }
            
            ivOptions.setVisibility(View.GONE);
            llStockControls.setVisibility(View.VISIBLE);
            tvCurrentStock.setText(String.valueOf(product.getStockCount()));

            itemView.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onProductClick(product);
                }
            });

            btnMinus.setVisibility(View.VISIBLE);
            btnPlus.setVisibility(View.VISIBLE);

            btnMinus.setOnClickListener(v -> {
                int current = product.getStockCount();
                if (current > 0 && actionListener != null) {
                    actionListener.onStockChanged(product, current - 1, getAdapterPosition());
                }
            });

            btnPlus.setOnClickListener(v -> {
                int current = product.getStockCount();
                if (actionListener != null) {
                    actionListener.onStockChanged(product, current + 1, getAdapterPosition());
                }
            });
        }
    }
}
