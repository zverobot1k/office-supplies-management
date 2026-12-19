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
import com.office.supplies.android.util.ValidationUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Заметки к заявке. Редактирование и удаление доступно автору или администратору.
 */
public final class NoteAdapter extends RecyclerView.Adapter<NoteAdapter.Holder> {

    public interface Listener {
        void onEdit(ApiModels.NoteResponse note);

        void onDelete(ApiModels.NoteResponse note);
    }

    private final List<ApiModels.NoteResponse> items = new ArrayList<>();
    private final Listener listener;
    private final String currentUsername;
    private final boolean admin;

    public NoteAdapter(Listener listener, String currentUsername, boolean admin) {
        this.listener = listener;
        this.currentUsername = currentUsername;
        this.admin = admin;
    }

    public void setItems(List<ApiModels.NoteResponse> newItems) {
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
                .inflate(R.layout.item_note, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        ApiModels.NoteResponse note = items.get(position);
        holder.tvAuthor.setText(FormatUtils.text(note.author));
        holder.tvTime.setText(FormatUtils.dateTime(note.createdAt));
        holder.tvBody.setText(FormatUtils.text(note.body));
        holder.tvPinned.setVisibility(note.pinned ? View.VISIBLE : View.GONE);

        boolean canModify = admin || (note.author != null && note.author.equalsIgnoreCase(currentUsername));
        holder.actions.setVisibility(canModify ? View.VISIBLE : View.GONE);
        holder.btnEdit.setOnClickListener(view -> listener.onEdit(note));
        holder.btnDelete.setOnClickListener(view -> listener.onDelete(note));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final TextView tvAuthor;
        final TextView tvTime;
        final TextView tvBody;
        final TextView tvPinned;
        final View actions;
        final View btnEdit;
        final View btnDelete;

        Holder(@NonNull View itemView) {
            super(itemView);
            tvAuthor = itemView.findViewById(R.id.tvNoteAuthor);
            tvTime = itemView.findViewById(R.id.tvNoteTime);
            tvBody = itemView.findViewById(R.id.tvNoteBody);
            tvPinned = itemView.findViewById(R.id.tvNotePinned);
            actions = itemView.findViewById(R.id.noteActions);
            btnEdit = itemView.findViewById(R.id.btnNoteEdit);
            btnDelete = itemView.findViewById(R.id.btnNoteDelete);
        }
    }
}
