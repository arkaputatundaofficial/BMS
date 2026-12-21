package dev.arkaputatunda.bms.adapters;

import android.content.Context;
import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Filter;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;

import dev.arkaputatunda.bms.R;
import dev.arkaputatunda.bms.models.Product;
import dev.arkaputatunda.bms.models.Service;

public class SearchAutoCompleteAdapter extends ArrayAdapter<Object> {
    
    private final List<Object> items = new ArrayList<>();
    
    public SearchAutoCompleteAdapter(Context context) {
        super(context, 0);
    }
    
    public void setItems(List<Object> newItems) {
        this.items.clear();
        this.items.addAll(newItems);
        notifyDataSetChanged();
    }
    
    @Override
    public int getCount() {
        return items.size();
    }
    
    @Nullable
    @Override
    public Object getItem(int position) {
        return items.get(position);
    }
    
    @Override
    public boolean isEnabled(int position) {
        Object item = getItem(position);
        if (item instanceof String) {
            String str = (String) item;
            return !str.startsWith("HEADER:");
        }
        return true;
    }

    @NonNull
    @Override
    public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
        if (convertView == null) {
            convertView = LayoutInflater.from(getContext()).inflate(R.layout.item_autocomplete_search, parent, false);
        }
        
        TextView tvSearchText = convertView.findViewById(R.id.tvSearchText);
        TextView tvSearchSubText = convertView.findViewById(R.id.tvSearchSubText);
        ImageButton btnRemoveRecent = convertView.findViewById(R.id.btnRemoveRecent);
        ImageView ivIcon = convertView.findViewById(R.id.ivIcon);
        
        Object item = getItem(position);
        
        if (item instanceof String) {
            String str = (String) item;
            if (str.startsWith("HEADER:")) {
                tvSearchText.setText(str.substring(7));
                tvSearchText.setTypeface(null, Typeface.BOLD);
                tvSearchSubText.setVisibility(View.GONE);
                btnRemoveRecent.setVisibility(View.GONE);
                ivIcon.setVisibility(View.GONE);
            }
        } else if (item instanceof Product) {
            Product product = (Product) item;
            tvSearchText.setText(product.getDisplayName());
            tvSearchText.setTypeface(null, Typeface.NORMAL);
            tvSearchSubText.setVisibility(View.VISIBLE);
            String stockPart = product.getStockCount() > 0 ? "Stock: " + product.getStockCount() : "<font color='red'>Out of Stock</font>";
            if (product.isExpired()) {
                String expiryPart = product.getFormattedExpiryDate().isEmpty() ? "EXPIRED" : "EXPIRED (" + product.getFormattedExpiryDate() + ")";
                tvSearchSubText.setText(android.text.Html.fromHtml(product.getFormattedPrice() + " • " + stockPart + " • <font color='#EF4444'><b>" + expiryPart + "</b></font>"));
            } else if (product.getStockCount() > 0) {
                tvSearchSubText.setText(product.getFormattedPrice() + " • Stock: " + product.getStockCount());
                tvSearchSubText.setTextColor(android.graphics.Color.GRAY);
            } else {
                tvSearchSubText.setText(android.text.Html.fromHtml(product.getFormattedPrice() + " • <font color='red'>Out of Stock</font>"));
            }
            btnRemoveRecent.setVisibility(View.GONE);
            ivIcon.setVisibility(View.VISIBLE);
            ivIcon.setImageResource(android.R.drawable.ic_menu_search);
        } else if (item instanceof Service) {
            Service service = (Service) item;
            tvSearchText.setText(service.getDisplayName());
            tvSearchText.setTypeface(null, Typeface.NORMAL);
            tvSearchSubText.setVisibility(View.VISIBLE);
            tvSearchSubText.setText(service.getFormattedPrice());
            btnRemoveRecent.setVisibility(View.GONE);
            ivIcon.setVisibility(View.VISIBLE);
            ivIcon.setImageResource(android.R.drawable.ic_menu_search);
        }
        
        return convertView;
    }
    
    @NonNull
    @Override
    public Filter getFilter() {
        return new Filter() {
            @Override
            protected FilterResults performFiltering(CharSequence constraint) {
                FilterResults results = new FilterResults();
                results.values = items;
                results.count = items.size();
                return results;
            }

            @Override
            protected void publishResults(CharSequence constraint, FilterResults results) {
                notifyDataSetChanged();
            }
            
            @Override
            public CharSequence convertResultToString(Object resultValue) {
                if (resultValue instanceof Product) {
                    return ((Product) resultValue).getDisplayName();
                } else if (resultValue instanceof Service) {
                    return ((Service) resultValue).getDisplayName();
                } else if (resultValue instanceof String) {
                    String str = (String) resultValue;
                    if (str.startsWith("HEADER:")) return "";
                    return str;
                }
                return super.convertResultToString(resultValue);
            }
        };
    }
}
