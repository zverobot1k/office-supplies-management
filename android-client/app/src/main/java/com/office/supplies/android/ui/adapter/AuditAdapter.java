package com.office.supplies.android.ui.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.office.supplies.android.R;
import com.office.supplies.android.model.ApiModels;
import com.office.supplies.android.util.FormatUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Журнал аудита: кто, что и когда сделал.
 */
public final class AuditAdapter extends RecyclerView.Adapter<AuditAdapter.Holder> {

    private final List<ApiModels.AuditEventResponse> items = new ArrayList<>();

    public void setItems(List<ApiModels.AuditEventResponse> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    public void appendItems(List<ApiModels.AuditEventResponse> more) {
        if (more == null || more.isEmpty()) {
            return;
        }
        int start = items.size();
        items.addAll(more);
        notifyItemRangeInserted(start, more.size());
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_audit, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        ApiModels.AuditEventResponse event = items.get(position);
        holder.tvActor.setText(FormatUtils.text(event.actor));
        holder.tvAction.setText(FormatUtils.text(event.action));
        holder.tvTime.setText(FormatUtils.dateTime(event.createdAt));
        String entity = FormatUtils.text(event.entityType)
                + (event.entityId == null ? "" : " #" + event.entityId);
        holder.tvEntity.setText(entity);
        holder.tvDetails.setText(FormatUtils.text(event.details));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final TextView tvActor;
        final TextView tvAction;
        final TextView tvTime;
        final TextView tvEntity;
        final TextView tvDetails;

        Holder(@NonNull View itemView) {
            super(itemView);
            tvActor = itemView.findViewById(R.id.tvAuditActor);
            tvAction = itemView.findViewById(R.id.tvAuditAction);
            tvTime = itemView.findViewById(R.id.tvAuditTime);
            tvEntity = itemView.findViewById(R.id.tvAuditEntity);
            tvDetails = itemView.findViewById(R.id.tvAuditDetails);
        }
    }
}
