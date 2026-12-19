package com.office.supplies.android.ui.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Switch;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.office.supplies.android.R;
import com.office.supplies.android.model.ApiModels;
import com.office.supplies.android.util.ValidationUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Администрирование пользователей: включение/отключение, смена роли и сброс пароля.
 */
public final class UserAdapter extends RecyclerView.Adapter<UserAdapter.Holder> {

    public interface Listener {
        void onEnabledChanged(ApiModels.UserResponse user, boolean enabled);

        void onRoleClick(ApiModels.UserResponse user);

        void onResetClick(ApiModels.UserResponse user);
    }

    private final List<ApiModels.UserResponse> items = new ArrayList<>();
    private final Listener listener;

    public UserAdapter(Listener listener) {
        this.listener = listener;
    }

    public void setItems(List<ApiModels.UserResponse> newItems) {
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
                .inflate(R.layout.item_user, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        ApiModels.UserResponse user = items.get(position);
        holder.tvUsername.setText(user.username);
        holder.tvRole.setText("Роль: " + ValidationUtils.roleName(user.role));

        StringBuilder status = new StringBuilder(user.enabled
                ? holder.itemView.getContext().getString(R.string.user_enabled)
                : holder.itemView.getContext().getString(R.string.user_disabled));
        if (user.mustChangePassword) {
            status.append(" • ").append(holder.itemView.getContext()
                    .getString(R.string.user_requires_change));
        }
        holder.tvStatus.setText(status.toString());

        holder.swEnabled.setOnCheckedChangeListener(null);
        holder.swEnabled.setChecked(user.enabled);
        holder.swEnabled.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked != user.enabled) {
                listener.onEnabledChanged(user, isChecked);
            }
        });
        holder.btnRole.setOnClickListener(view -> listener.onRoleClick(user));
        holder.btnReset.setOnClickListener(view -> listener.onResetClick(user));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final TextView tvUsername;
        final TextView tvRole;
        final TextView tvStatus;
        final Switch swEnabled;
        final View btnRole;
        final View btnReset;

        Holder(@NonNull View itemView) {
            super(itemView);
            tvUsername = itemView.findViewById(R.id.tvUserUsername);
            tvRole = itemView.findViewById(R.id.tvUserRole);
            tvStatus = itemView.findViewById(R.id.tvUserStatus);
            swEnabled = itemView.findViewById(R.id.swUserEnabled);
            btnRole = itemView.findViewById(R.id.btnUserRole);
            btnReset = itemView.findViewById(R.id.btnUserReset);
        }
    }
}
