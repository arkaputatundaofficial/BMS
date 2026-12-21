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
import dev.arkaputatunda.bms.models.EmployeeProfile;

public class EmployeeAdapter extends RecyclerView.Adapter<EmployeeAdapter.EmployeeViewHolder> {

    private List<EmployeeProfile> employees = new ArrayList<>();
    private final OnEmployeeClickListener listener;

    public interface OnEmployeeClickListener {
        void onEmployeeClick(EmployeeProfile employee);
    }

    public EmployeeAdapter(OnEmployeeClickListener listener) {
        this.listener = listener;
    }

    public void setEmployees(List<EmployeeProfile> employees) {
        this.employees = employees;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public EmployeeViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_employee, parent, false);
        return new EmployeeViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull EmployeeViewHolder holder, int position) {
        EmployeeProfile employee = employees.get(position);
        holder.bind(employee, listener);
    }

    @Override
    public int getItemCount() {
        return employees.size();
    }

    static class EmployeeViewHolder extends RecyclerView.ViewHolder {
        TextView tvName, tvDetails;

        public EmployeeViewHolder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvEmployeeName);
            tvDetails = itemView.findViewById(R.id.tvEmployeeDetails);
        }

        public void bind(EmployeeProfile employee, OnEmployeeClickListener listener) {
            tvName.setText(employee.getFullName() == null || employee.getFullName().isEmpty() ? "No Name" : employee.getFullName());
            String roleText = employee.getRole() != null ? employee.getRole().toUpperCase() : "EMPLOYEE";
            String uidText = employee.getUid() != null ? employee.getUid() : "N/A";
            tvDetails.setText("UID: " + uidText + " | Role: " + roleText);
            
            itemView.setOnClickListener(v -> listener.onEmployeeClick(employee));
        }
    }
}
