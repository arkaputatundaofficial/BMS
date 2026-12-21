package dev.arkaputatunda.bms.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Filter;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;

import dev.arkaputatunda.bms.models.Customer;

public class CustomerAutoCompleteAdapter extends ArrayAdapter<Customer> {
    
    private final List<Customer> customers = new ArrayList<>();
    
    public CustomerAutoCompleteAdapter(Context context) {
        super(context, 0);
    }
    
    public void setCustomers(List<Customer> newCustomers) {
        this.customers.clear();
        this.customers.addAll(newCustomers);
        notifyDataSetChanged();
    }
    
    @Override
    public int getCount() {
        return customers.size();
    }
    
    @Nullable
    @Override
    public Customer getItem(int position) {
        return customers.get(position);
    }

    @NonNull
    @Override
    public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
        if (convertView == null) {
            convertView = LayoutInflater.from(getContext()).inflate(android.R.layout.simple_dropdown_item_1line, parent, false);
        }
        
        TextView text = convertView.findViewById(android.R.id.text1);
        Customer customer = getItem(position);
        if (customer != null) {
            text.setText(customer.getDisplayName());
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
                results.values = customers;
                results.count = customers.size();
                return results;
            }

            @Override
            protected void publishResults(CharSequence constraint, FilterResults results) {
                notifyDataSetChanged();
            }
            
            @Override
            public CharSequence convertResultToString(Object resultValue) {
                if (resultValue instanceof Customer) {
                    return ((Customer) resultValue).getPhone();
                }
                return super.convertResultToString(resultValue);
            }
        };
    }
}
