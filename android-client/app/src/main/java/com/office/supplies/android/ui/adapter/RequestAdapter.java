package com.office.supplies.android.ui.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.office.supplies.android.R;
import com.office.supplies.android.model.ApiModels;
import com.office.supplies.android.util.FormatUtils;
import com.office.supplies.android.util.UiUtils;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Список заявок с поддержкой множественного выбора для массовых операций.
 */
public final class RequestAdapter extends RecyclerView.Adapter<RequestAdapter.Holder> {

    public interface Listener {
        void onRequestClick(ApiModels.RequestListItem item);

        void onSelectionChanged();
    }

    private final List<ApiModels.RequestListItem> items = new ArrayList<>();
    private final Set<Long> selectedIds = new LinkedHashSet<>();
    private final Listener listener;
    private boolean selectionVisible;

    public RequestAdapter(Listener listener, boolean selectionVisible) {
        this.listener = listener;
        this.selectionVisible = selectionVisible;
    }

    public void setItems(List<ApiModels.RequestListItem> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        selectedIds.clear();
        notifyDataSetChanged();
    }

    public void appendItems(List<ApiModels.RequestListItem> more) {
        if (more == null || more.isEmpty()) {
            return;
        }
        int start = items.size();
        items.addAll(more);
        notifyItemRangeInserted(start, more.size());
    }

    public void setSelectionVisible(boolean visible) {
        if (selectionVisible != visible) {
            selectionVisible = visible;
            notifyDataSetChanged();
        }
    }

    public void selectAllLoaded() {
        for (ApiModels.RequestListItem item : items) {
            selectedIds.add(item.id);
        }
        notifyDataSetChanged();
        listener.onSelectionChanged();
    }

    public void clearSelection() {
        if (selectedIds.isEmpty()) {
            return;
        }
        selectedIds.clear();
        notifyDataSetChanged();
        listener.onSelectionChanged();
    }

    public List<Long> getSelectedIds() {
        return new ArrayList<>(selectedIds);
    }

    public int getSelectedCount() {
        return selectedIds.size();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_request, parent, false);
        return new Holder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        ApiModels.RequestListItem item = items.get(position);
        holder.tvNumber.setText("Заявка №" + item.id);
        holder.tvArchived.setVisibility(item.archived ? View.VISIBLE : View.GONE);
        String statusName = item.statusName != null && !item.statusName.isBlank()
                ? item.statusName : FormatUtils.text(item.status);
        holder.tvStatus.setText(statusName);
        holder.tvStatus.setTextColor(UiUtils.statusColor(holder.itemView.getContext(), item.status));
        holder.tvEmployee.setText(FormatUtils.text(item.employeeName));
        holder.tvMeta.setText(FormatUtils.date(item.requestDate) + " • "
                + FormatUtils.text(item.employeeDepartment));
        holder.tvItems.setText("Позиций: " + item.itemCount);
        holder.tvTotal.setText(FormatUtils.money(item.total));

        if (item.comment == null || item.comment.isBlank()) {
            holder.tvComment.setVisibility(View.GONE);
        } else {
            holder.tvComment.setVisibility(View.VISIBLE);
            holder.tvComment.setText(item.comment);
        }

        holder.cbSelect.setVisibility(selectionVisible ? View.VISIBLE : View.GONE);
        holder.cbSelect.setOnCheckedChangeListener(null);
        holder.cbSelect.setChecked(selectedIds.contains(item.id));
        if (selectionVisible) {
            holder.cbSelect.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (isChecked) {
                    selectedIds.add(item.id);
                } else {
                    selectedIds.remove(item.id);
                }
                listener.onSelectionChanged();
            });
        }

        holder.itemView.setOnClickListener(view -> listener.onRequestClick(item));
        holder.itemView.setOnLongClickListener(view -> {
            if (selectionVisible) {
                holder.cbSelect.toggle();
                return true;
            }
            return false;
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final CheckBox cbSelect;
        final TextView tvNumber;
        final TextView tvArchived;
        final TextView tvStatus;
        final TextView tvEmployee;
        final TextView tvMeta;
        final TextView tvItems;
        final TextView tvTotal;
        final TextView tvComment;

        Holder(@NonNull View itemView) {
            super(itemView);
            cbSelect = itemView.findViewById(R.id.cbSelect);
            tvNumber = itemView.findViewById(R.id.tvRequestNumber);
            tvArchived = itemView.findViewById(R.id.tvRequestArchived);
            tvStatus = itemView.findViewById(R.id.tvRequestStatus);
            tvEmployee = itemView.findViewById(R.id.tvRequestEmployee);
            tvMeta = itemView.findViewById(R.id.tvRequestMeta);
            tvItems = itemView.findViewById(R.id.tvRequestItems);
            tvTotal = itemView.findViewById(R.id.tvRequestTotal);
            tvComment = itemView.findViewById(R.id.tvRequestComment);
        }
    }
}
