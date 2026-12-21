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
import dev.arkaputatunda.bms.models.Customer;

public class CustomerAdapter extends RecyclerView.Adapter<CustomerAdapter.CustomerViewHolder> {

    private List<Customer> customers = new ArrayList<>();
    private final OnCustomerActionListener listener;

    public interface OnCustomerActionListener {
        void onEdit(Customer customer);
        void onDelete(Customer customer);
    }

    public CustomerAdapter(OnCustomerActionListener listener) {
        this.listener = listener;
    }

    public void setCustomers(List<Customer> customers) {
        this.customers = customers;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public CustomerViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_customer, parent, false);
        return new CustomerViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull CustomerViewHolder holder, int position) {
        Customer customer = customers.get(position);
        holder.bind(customer, listener);
    }

    @Override
    public int getItemCount() {
        return customers.size();
    }

    static class CustomerViewHolder extends RecyclerView.ViewHolder {
        TextView tvName, tvPhone, tvDetails;
        ImageButton btnEdit, btnDelete;

        public CustomerViewHolder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvCustomerName);
            tvPhone = itemView.findViewById(R.id.tvCustomerPhone);
            tvDetails = itemView.findViewById(R.id.tvCustomerDetails);
            btnEdit = itemView.findViewById(R.id.btnEditCustomer);
            btnDelete = itemView.findViewById(R.id.btnDeleteCustomer);
        }

        public void bind(Customer customer, OnCustomerActionListener listener) {
            String nameText = customer.getName() == null || customer.getName().trim().isEmpty() ? "No Name" : customer.getName().trim();
            tvName.setText(nameText);
            tvPhone.setText(customer.getPhone());
            
            String genderText = customer.getGender() == null || customer.getGender().trim().isEmpty() ? "Not specified" : customer.getGender().trim();
            tvDetails.setText("Gender: " + genderText + " | Coins: " + (int)customer.getCoinsBalance());

            if (btnEdit != null) {
                btnEdit.setOnClickListener(v -> listener.onEdit(customer));
            }
            if (btnDelete != null) {
                btnDelete.setOnClickListener(v -> listener.onDelete(customer));
            }
        }
    }
}
