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
import dev.arkaputatunda.bms.models.Fingerprint;

public class FingerprintAdapter extends RecyclerView.Adapter<FingerprintAdapter.FingerprintViewHolder> {

    private List<Fingerprint> fingerprints = new ArrayList<>();
    private final OnFingerprintClickListener listener;

    public interface OnFingerprintClickListener {
        void onFingerprintClick(Fingerprint fingerprint);
        void onDeleteClick(Fingerprint fingerprint);
    }

    public FingerprintAdapter(OnFingerprintClickListener listener) {
        this.listener = listener;
    }

    public void setFingerprints(List<Fingerprint> fingerprints) {
        this.fingerprints = fingerprints != null ? fingerprints : new ArrayList<>();
        notifyDataSetChanged();
    }

    public List<Fingerprint> getFingerprints() {
        return fingerprints;
    }

    @NonNull
    @Override
    public FingerprintViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_fingerprint, parent, false);
        return new FingerprintViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull FingerprintViewHolder holder, int position) {
        Fingerprint item = fingerprints.get(position);
        holder.bind(item, listener);
    }

    @Override
    public int getItemCount() {
        return fingerprints.size();
    }

    static class FingerprintViewHolder extends RecyclerView.ViewHolder {
        TextView tvFingerprintName;
        TextView tvFingerprintId;
        ImageButton ibDeleteFingerprint;

        public FingerprintViewHolder(@NonNull View itemView) {
            super(itemView);
            tvFingerprintName = itemView.findViewById(R.id.tvFingerprintName);
            tvFingerprintId = itemView.findViewById(R.id.tvFingerprintId);
            ibDeleteFingerprint = itemView.findViewById(R.id.ibDeleteFingerprint);
        }

        public void bind(final Fingerprint item, final OnFingerprintClickListener listener) {
            tvFingerprintName.setText(item.getName() != null && !item.getName().isEmpty() ? item.getName() : "Fingerprint");
            tvFingerprintId.setText(item.getId() != null ? item.getId() : "—");

            itemView.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onFingerprintClick(item);
                }
            });

            ibDeleteFingerprint.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onDeleteClick(item);
                }
            });
        }
    }
}
