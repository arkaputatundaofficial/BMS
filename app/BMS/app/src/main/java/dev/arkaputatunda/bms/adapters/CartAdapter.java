package dev.arkaputatunda.bms.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import dev.arkaputatunda.bms.R;
import dev.arkaputatunda.bms.models.CartItem;

public class CartAdapter extends RecyclerView.Adapter<CartAdapter.CartViewHolder> {

    private final List<CartItem> cartItems = new ArrayList<>();
    private final OnCartChangedListener listener;

    public interface OnCartChangedListener {
        void onCartChanged();
    }

    public CartAdapter(OnCartChangedListener listener) {
        this.listener = listener;
    }

    public void addItem(Object item) {
        // Check for duplicates
        for (int i = 0; i < cartItems.size(); i++) {
            CartItem ci = cartItems.get(i);
            Object existing = ci.getItem();
            if (existing.getClass() == item.getClass()) {
                if (existing instanceof dev.arkaputatunda.bms.models.Product) {
                    if (((dev.arkaputatunda.bms.models.Product) existing).getId() == ((dev.arkaputatunda.bms.models.Product) item).getId()) {
                        ci.setQuantity(ci.getQuantity() + 1);
                        notifyItemChanged(i);
                        if (listener != null) listener.onCartChanged();
                        return;
                    }
                } else if (existing instanceof dev.arkaputatunda.bms.models.Service) {
                    if (((dev.arkaputatunda.bms.models.Service) existing).getId() == ((dev.arkaputatunda.bms.models.Service) item).getId()) {
                        ci.setQuantity(ci.getQuantity() + 1);
                        notifyItemChanged(i);
                        if (listener != null) listener.onCartChanged();
                        return;
                    }
                }
            }
        }
        
        // Add at the top of the list if not duplicated
        cartItems.add(0, new CartItem(item, 1));
        notifyItemInserted(0);
        // Shift all elements
        notifyItemRangeChanged(1, cartItems.size() - 1);
        if (listener != null) listener.onCartChanged();
    }

    public void removeItem(int position) {
        if (position >= 0 && position < cartItems.size()) {
            cartItems.remove(position);
            notifyItemRemoved(position);
            notifyItemRangeChanged(position, cartItems.size() - position);
            if (listener != null) listener.onCartChanged();
        }
    }

    public List<CartItem> getItems() {
        return cartItems;
    }

    public float getTotalAmount() {
        float total = 0f;
        for (CartItem item : cartItems) {
            total += item.getTotalPrice();
        }
        return total;
    }

    @NonNull
    @Override
    public CartViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_cart, parent, false);
        return new CartViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull CartViewHolder holder, int position) {
        CartItem cartItem = cartItems.get(position);
        holder.tvItemName.setText(cartItem.getName());
        boolean isExpired = cartItem.getItem() instanceof dev.arkaputatunda.bms.models.Product && ((dev.arkaputatunda.bms.models.Product) cartItem.getItem()).isExpired();
        if (isExpired) {
            holder.tvItemMeta.setText(android.text.Html.fromHtml(String.format(java.util.Locale.US, "₹%.2f * %d • <font color='#EF4444'><b>EXPIRED</b></font>", cartItem.getPrice(), cartItem.getQuantity())));
        } else {
            holder.tvItemMeta.setText(String.format(java.util.Locale.US, "₹%.2f * %d", cartItem.getPrice(), cartItem.getQuantity()));
        }
        holder.tvQuantity.setText(String.valueOf(cartItem.getQuantity()));
        holder.tvItemTotalAmount.setText(String.format("₹%.2f", cartItem.getTotalPrice()));

        holder.btnPlus.setOnClickListener(v -> {
            int pos = holder.getAdapterPosition();
            if (pos != RecyclerView.NO_POSITION) {
                cartItem.setQuantity(cartItem.getQuantity() + 1);
                notifyItemChanged(pos);
                if (listener != null) listener.onCartChanged();
            }
        });

        holder.btnMinus.setOnClickListener(v -> {
            int pos = holder.getAdapterPosition();
            if (pos != RecyclerView.NO_POSITION) {
                if (cartItem.getQuantity() > 1) {
                    cartItem.setQuantity(cartItem.getQuantity() - 1);
                    notifyItemChanged(pos);
                    if (listener != null) listener.onCartChanged();
                } else {
                    removeItem(pos);
                }
            }
        });
    }

    @Override
    public int getItemCount() {
        return cartItems.size();
    }

    static class CartViewHolder extends RecyclerView.ViewHolder {
        TextView tvItemName, tvItemMeta, tvQuantity, tvItemTotalAmount;
        ImageButton btnMinus, btnPlus;

        public CartViewHolder(@NonNull View itemView) {
            super(itemView);
            tvItemName = itemView.findViewById(R.id.tvItemName);
            tvItemMeta = itemView.findViewById(R.id.tvItemMeta);
            tvQuantity = itemView.findViewById(R.id.tvQuantity);
            tvItemTotalAmount = itemView.findViewById(R.id.tvItemTotalAmount);
            btnMinus = itemView.findViewById(R.id.btnMinus);
            btnPlus = itemView.findViewById(R.id.btnPlus);
        }
    }
}
