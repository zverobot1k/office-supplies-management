package com.office.supplies.android.ui.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Switch;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.office.supplies.android.R;
import com.office.supplies.android.model.ApiModels;
import com.office.supplies.android.util.FormatUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Справочник сотрудников: переключатель активности доступен только администратору.
 */
public final class EmployeeAdapter extends RecyclerView.Adapter<EmployeeAdapter.Holder> {

    public interface Listener {
        void onEmployeeClick(ApiModels.EmployeeResponse employee);

        void onActiveChanged(ApiModels.EmployeeResponse employee, boolean active);
    }

    private final List<ApiModels.EmployeeResponse> items = new ArrayList<>();
    private final Listener listener;
    private final boolean admin;

    public EmployeeAdapter(Listener listener, boolean admin) {
        this.listener = listener;
        this.admin = admin;
    }

    public void setItems(List<ApiModels.EmployeeResponse> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_employee, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        ApiModels.EmployeeResponse employee = items.get(position);
        holder.tvName.setText(FormatUtils.text(employee.fullName));
        holder.tvEmail.setText(FormatUtils.text(employee.email));
        holder.tvMeta.setText(FormatUtils.text(employee.department) + " • "
                + FormatUtils.text(employee.position));

        holder.tvBadge.setText(employee.active ? R.string.employee_active : R.string.employee_inactive);
        int color = ContextCompat.getColor(holder.itemView.getContext(),
                employee.active ? R.color.success : R.color.archived);
        holder.tvBadge.setTextColor(color);

        holder.switchRow.setVisibility(admin ? View.VISIBLE : View.GONE);
        holder.swActive.setOnCheckedChangeListener(null);
        holder.swActive.setChecked(employee.active);
        if (admin) {
            holder.swActive.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (isChecked != employee.active) {
                    listener.onActiveChanged(employee, isChecked);
                }
            });
        }

        if (admin) {
            holder.itemView.setOnClickListener(view -> listener.onEmployeeClick(employee));
        } else {
            holder.itemView.setOnClickListener(null);
            holder.itemView.setClickable(false);
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final TextView tvName;
        final TextView tvEmail;
        final TextView tvMeta;
        final TextView tvBadge;
        final View switchRow;
        final Switch swActive;

        Holder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvEmployeeName);
            tvEmail = itemView.findViewById(R.id.tvEmployeeEmail);
            tvMeta = itemView.findViewById(R.id.tvEmployeeMeta);
            tvBadge = itemView.findViewById(R.id.tvEmployeeBadge);
            switchRow = itemView.findViewById(R.id.employeeSwitchRow);
            swActive = itemView.findViewById(R.id.swEmployeeActive);
        }
    }
}
