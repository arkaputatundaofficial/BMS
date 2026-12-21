package dev.arkaputatunda.bms.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import dev.arkaputatunda.bms.R;
import dev.arkaputatunda.bms.models.Service;

public class ServiceAdapter extends RecyclerView.Adapter<ServiceAdapter.ServiceViewHolder> {

    public interface OnServiceClickListener {
        void onServiceClick(Service service);
    }

    public interface OnServiceActionListener {
        void onEdit(Service service);
        void onDelete(Service service);
    }

    private final List<Service> services = new ArrayList<>();
    private OnServiceClickListener listener;
    private OnServiceActionListener actionListener;
    private boolean isAdmin = true;

    public void setAdmin(boolean admin) {
        this.isAdmin = admin;
    }

    public void setServices(List<Service> items) {
        services.clear();
        if (items != null) {
            services.addAll(items);
        }
        notifyDataSetChanged();
    }

    public void setOnServiceClickListener(OnServiceClickListener listener) {
        this.listener = listener;
    }

    public void setOnServiceActionListener(OnServiceActionListener actionListener) {
        this.actionListener = actionListener;
    }

    @NonNull
    @Override
    public ServiceViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_catalogue, parent, false);
        return new ServiceViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ServiceViewHolder holder, int position) {
        holder.bind(services.get(position));
    }

    @Override
    public int getItemCount() {
        return services.size();
    }

    class ServiceViewHolder extends RecyclerView.ViewHolder {

        private final TextView tvName;
        private final TextView tvPrice;
        private final TextView tvMeta;
        private final View ivOptions;
        private final View llStockControls;

        ServiceViewHolder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvName);
            tvPrice = itemView.findViewById(R.id.tvPrice);
            tvMeta = itemView.findViewById(R.id.tvMeta);
            ivOptions = itemView.findViewById(R.id.ivOptions);
            llStockControls = itemView.findViewById(R.id.llStockControls);
        }

        void bind(Service service) {
            tvName.setText(service.getDisplayName());
            tvPrice.setText(service.getFormattedPrice());
            llStockControls.setVisibility(View.GONE);

            if (service.isActive()) {
                tvMeta.setText(R.string.status_active);
                tvMeta.setTextColor(ContextCompat.getColor(itemView.getContext(), R.color.accent_green));
            } else {
                tvMeta.setText(R.string.status_inactive);
                tvMeta.setTextColor(ContextCompat.getColor(itemView.getContext(), R.color.accent_red));
            }

            itemView.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onServiceClick(service);
                }
            });

            if (isAdmin) {
                ivOptions.setVisibility(View.VISIBLE);
                ivOptions.setOnClickListener(v -> {
                    android.widget.PopupMenu popup = new android.widget.PopupMenu(v.getContext(), v);
                    popup.getMenu().add(0, 1, 0, "Edit");
                    popup.getMenu().add(0, 2, 1, "Delete");
                    popup.setOnMenuItemClickListener(item -> {
                        if (actionListener != null) {
                            if (item.getItemId() == 1) {
                                actionListener.onEdit(service);
                                return true;
                            } else if (item.getItemId() == 2) {
                                actionListener.onDelete(service);
                                return true;
                            }
                        }
                        return false;
                    });
                    popup.show();
                });
            } else {
                ivOptions.setVisibility(View.GONE);
                ivOptions.setOnClickListener(null);
            }
        }
    }
}
