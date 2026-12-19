package com.office.supplies.android.ui;

import android.content.Intent;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.office.supplies.android.R;
import com.office.supplies.android.model.ApiModels;
import com.office.supplies.android.net.ApiRunner;
import com.office.supplies.android.ui.adapter.NoteAdapter;
import com.office.supplies.android.util.FormatUtils;
import com.office.supplies.android.util.UiUtils;
import com.office.supplies.android.util.ValidationUtils;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;

/**
 * Карточка заявки: все поля, архив/восстановление, окончательное удаление (ADMIN + архив),
 * теги, позиции и заметки с закреплением.
 */
public final class RequestDetailActivity extends BaseActivity implements NoteAdapter.Listener {

    public static final String EXTRA_REQUEST_ID = "request_id";

    private long requestId;
    private SwipeRefreshLayout swipe;
    private CircularProgressIndicator progress;
    private TextView tvNumber;
    private TextView tvArchived;
    private TextView tvStatus;
    private TextView tvEmployee;
    private TextView tvDepartment;
    private TextView tvStatusText;
    private TextView tvDate;
    private TextView tvComment;
    private TextView tvTotal;
    private TextView tvItemCount;
    private TextView tvComputed;
    private TextView tvCreated;
    private TextView tvUpdated;
    private TextView tvVersion;
    private MaterialButton btnEdit;
    private MaterialButton btnArchive;
    private MaterialButton btnRestore;
    private MaterialButton btnDeleteFinal;
    private MaterialButton btnAddTag;
    private MaterialButton btnAddNote;
    private ChipGroup chipGroupTags;
    private LinearLayout llItems;
    private RecyclerView rvNotes;
    private TextView tvNotesEmpty;

    private NoteAdapter noteAdapter;
    private ApiModels.RequestDetails details;
    private boolean loading;
    private boolean loadedOnce;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!ensureSession()) {
            return;
        }
        requestId = getIntent().getLongExtra(EXTRA_REQUEST_ID, 0);
        if (requestId <= 0) {
            finish();
            return;
        }
        setContentView(R.layout.activity_request_detail);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationIcon(android.R.drawable.ic_menu_revert);
        toolbar.setNavigationOnClickListener(view -> finish());

        swipe = findViewById(R.id.swipeDetail);
        progress = findViewById(R.id.progressDetail);
        tvNumber = findViewById(R.id.tvDetailNumber);
        tvArchived = findViewById(R.id.tvDetailArchived);
        tvStatus = findViewById(R.id.tvDetailStatus);
        tvEmployee = findViewById(R.id.tvDetailEmployee);
        tvDepartment = findViewById(R.id.tvDetailDepartment);
        tvStatusText = findViewById(R.id.tvDetailStatusText);
        tvDate = findViewById(R.id.tvDetailDate);
        tvComment = findViewById(R.id.tvDetailComment);
        tvTotal = findViewById(R.id.tvDetailTotal);
        tvItemCount = findViewById(R.id.tvDetailItemCount);
        tvComputed = findViewById(R.id.tvDetailComputed);
        tvCreated = findViewById(R.id.tvDetailCreated);
        tvUpdated = findViewById(R.id.tvDetailUpdated);
        tvVersion = findViewById(R.id.tvDetailVersion);
        btnEdit = findViewById(R.id.btnDetailEdit);
        btnArchive = findViewById(R.id.btnDetailArchive);
        btnRestore = findViewById(R.id.btnDetailRestore);
        btnDeleteFinal = findViewById(R.id.btnDetailDeleteFinal);
        btnAddTag = findViewById(R.id.btnDetailAddTag);
        btnAddNote = findViewById(R.id.btnDetailAddNote);
        chipGroupTags = findViewById(R.id.chipGroupTags);
        llItems = findViewById(R.id.llDetailItems);
        rvNotes = findViewById(R.id.rvNotes);
        tvNotesEmpty = findViewById(R.id.tvNotesEmpty);

        String username = session.getCurrentUser() == null ? "" : session.getCurrentUser().username;
        noteAdapter = new NoteAdapter(this, username, session.isAdmin());
        rvNotes.setLayoutManager(new LinearLayoutManager(this));
        rvNotes.setNestedScrollingEnabled(false);
        rvNotes.setAdapter(noteAdapter);

        swipe.setOnRefreshListener(this::loadAll);
        btnEdit.setOnClickListener(view -> {
            Intent intent = new Intent(this, RequestFormActivity.class);
            intent.putExtra(RequestFormActivity.EXTRA_REQUEST_ID, requestId);
            startActivity(intent);
        });
        btnArchive.setOnClickListener(view -> {
            performAction(api.archiveRequest(requestId), "Заявка архивирована.");
        });
        btnRestore.setOnClickListener(view -> {
            performAction(api.restoreRequest(requestId), "Заявка восстановлена из архива.");
        });
        btnDeleteFinal.setOnClickListener(view -> UiUtils.confirm(this,
                getString(R.string.action_delete_final),
                "Заявка будет удалена без возможности восстановления. Продолжить?",
                this::finalDelete));
        btnAddTag.setOnClickListener(view -> showTagDialog());
        btnAddNote.setOnClickListener(view -> showNoteDialog(null));

        loadAll();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (loadedOnce) {
            loadAll();
        } else {
            loadedOnce = true;
        }
    }

    private void loadAll() {
        if (loading) {
            return;
        }
        loading = true;
        progress.setVisibility(View.VISIBLE);
        ApiRunner.task(() -> new Loaded(
                ApiRunner.execute(api.requestDetails(requestId)),
                ApiRunner.execute(api.notes(requestId))), new ApiRunner.Callback<>() {
            @Override
            public void onSuccess(Loaded loaded) {
                loading = false;
                progress.setVisibility(View.GONE);
                swipe.setRefreshing(false);
                details = loaded.details;
                bindDetails(loaded.details);
                noteAdapter.setItems(loaded.notes);
                tvNotesEmpty.setVisibility(loaded.notes == null || loaded.notes.isEmpty()
                        ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onError(String message, int code) {
                loading = false;
                progress.setVisibility(View.GONE);
                swipe.setRefreshing(false);
                if (code == 404) {
                    UiUtils.showMessage(RequestDetailActivity.this, "Заявка не найдена", message);
                    finish();
                } else if (code != 401 && code != 403) {
                    showError(message);
                }
            }
        });
    }

    private void bindDetails(ApiModels.RequestDetails loaded) {
        if (loaded == null || loaded.request == null) {
            return;
        }
        ApiModels.RequestResponse request = loaded.request;
        boolean archived = loaded.archived;
        boolean canEdit = session.canEdit();

        tvNumber.setText("Заявка №" + request.id);
        tvArchived.setText(archived ? R.string.badge_archived : R.string.badge_active);
        tvArchived.setTextColor(getColor(archived ? R.color.archived : R.color.success));

        String statusName = request.statusName != null && !request.statusName.isBlank()
                ? request.statusName : ValidationUtils.displayStatus(request.status);
        tvStatus.setText(statusName);
        tvStatus.setTextColor(UiUtils.statusColor(this, request.status));
        tvStatusText.setText(statusName);

        tvEmployee.setText(FormatUtils.text(request.employeeName));
        tvDepartment.setText(FormatUtils.text(request.employeeDepartment));
        tvDate.setText(FormatUtils.date(request.requestDate));
        tvComment.setText(FormatUtils.text(request.comment));
        tvTotal.setText(FormatUtils.money(request.total));
        tvItemCount.setText(String.valueOf(request.itemCount));
        tvComputed.setText(FormatUtils.money(request.total) + " — сумма позиций заявки");
        tvCreated.setText(FormatUtils.dateTime(request.createdAt));
        tvUpdated.setText(FormatUtils.dateTime(request.updatedAt));
        tvVersion.setText("v" + (request.version == null ? 1 : request.version));

        btnEdit.setVisibility(canEdit && request.editable ? View.VISIBLE : View.GONE);
        btnArchive.setVisibility(canEdit && !archived ? View.VISIBLE : View.GONE);
        btnRestore.setVisibility(canEdit && archived ? View.VISIBLE : View.GONE);
        btnDeleteFinal.setVisibility(session.isAdmin() && archived ? View.VISIBLE : View.GONE);
        btnAddTag.setVisibility(canEdit ? View.VISIBLE : View.GONE);
        btnAddNote.setVisibility(View.VISIBLE);
        btnEdit.setEnabled(request.editable);

        bindTags(loaded.tags);
        bindItems(request.items == null ? new ArrayList<>() : request.items);
    }

    private void bindTags(List<String> tags) {
        chipGroupTags.removeAllViews();
        if (tags == null || tags.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("Тегов нет.");
            empty.setTextColor(getColor(R.color.textSecondary));
            empty.setTextSize(13f);
            chipGroupTags.addView(empty);
            return;
        }
        boolean canEdit = session.canEdit();
        for (String tag : tags) {
            Chip chip = new Chip(this);
            chip.setText(tag);
            chip.setCheckable(false);
            chip.setCloseIconVisible(canEdit);
            if (canEdit) {
                chip.setOnCloseIconClickListener(view -> removeTag(tag));
            }
            chipGroupTags.addView(chip);
        }
    }

    private void bindItems(List<ApiModels.ItemResponse> items) {
        llItems.removeAllViews();
        if (items.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("Позиции отсутствуют.");
            empty.setTextColor(getColor(R.color.textSecondary));
            llItems.addView(empty);
            return;
        }
        for (ApiModels.ItemResponse item : items) {
            LinearLayout block = new LinearLayout(this);
            block.setOrientation(LinearLayout.VERTICAL);
            int padding = dp(8);
            block.setPadding(0, padding, 0, padding);

            TextView name = new TextView(this);
            name.setText(FormatUtils.text(item.name));
            name.setTextColor(getColor(R.color.textPrimary));
            name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
            name.setTypeface(name.getTypeface(), android.graphics.Typeface.BOLD);
            block.addView(name);

            TextView meta = new TextView(this);
            meta.setText(FormatUtils.text(item.category) + " • " + item.quantity + " "
                    + FormatUtils.text(item.unit) + " × " + FormatUtils.money(item.unitPrice));
            meta.setTextColor(getColor(R.color.textSecondary));
            meta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            block.addView(meta);

            TextView line = new TextView(this);
            line.setText("Сумма: " + FormatUtils.money(item.lineTotal != null
                    ? item.lineTotal : item.unitPrice == null ? null
                    : item.unitPrice.multiply(java.math.BigDecimal.valueOf(item.quantity))));
            line.setTextColor(getColor(R.color.primary));
            line.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
            block.addView(line);

            llItems.addView(block);
        }
    }

    private <T> void performAction(Call<T> call, String successMessage) {
        progress.setVisibility(View.VISIBLE);
        ApiRunner.task(() -> ApiRunner.execute(call), new ApiRunner.Callback<>() {
            @Override
            public void onSuccess(T data) {
                progress.setVisibility(View.GONE);
                UiUtils.toast(RequestDetailActivity.this, successMessage);
                loadAll();
            }

            @Override
            public void onError(String message, int code) {
                progress.setVisibility(View.GONE);
                if (code != 401 && code != 403) {
                    showError(message);
                }
            }
        });
    }

    private void finalDelete() {
        progress.setVisibility(View.VISIBLE);
        ApiRunner.task(() -> ApiRunner.execute(api.finalDeleteRequest(requestId)),
                new ApiRunner.Callback<>() {
                    @Override
                    public void onSuccess(Void ignored) {
                        progress.setVisibility(View.GONE);
                        UiUtils.toast(RequestDetailActivity.this, "Заявка удалена окончательно.");
                        finish();
                    }

                    @Override
                    public void onError(String message, int code) {
                        progress.setVisibility(View.GONE);
                        if (code != 401 && code != 403) {
                            showError(message);
                        }
                    }
                });
    }

    // ------------------------------------------------------------------ теги

    private void showTagDialog() {
        View view = getLayoutInflater().inflate(R.layout.dialog_tag, null);
        EditText etTag = view.findViewById(R.id.etTagInput);
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.dialog_tag_title)
                .setView(view)
                .setNegativeButton(R.string.dialog_cancel, null)
                .setPositiveButton(R.string.action_add_tag, null)
                .create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String tag = ValidationUtils.trim(etTag.getText().toString());
            if (tag.isEmpty() || !ValidationUtils.isValidTag(tag)) {
                showError("Некорректный тег. Допустимы буквы, цифры, пробел, дефис и подчёркивание (до 50 символов).");
                return;
            }
            dialog.dismiss();
            progress.setVisibility(View.VISIBLE);
            ApiRunner.task(() -> ApiRunner.execute(api.addTag(requestId, new ApiModels.TagRequest(tag))),
                    new ApiRunner.Callback<>() {
                        @Override
                        public void onSuccess(List<String> tags) {
                            progress.setVisibility(View.GONE);
                            if (details != null) {
                                details.tags = tags;
                                bindTags(tags);
                            }
                        }

                        @Override
                        public void onError(String message, int code) {
                            progress.setVisibility(View.GONE);
                            if (code != 401 && code != 403) {
                                showError(message);
                            }
                        }
                    });
        });
    }

    private void removeTag(String tag) {
        progress.setVisibility(View.VISIBLE);
        ApiRunner.task(() -> ApiRunner.execute(api.removeTag(requestId, tag)),
                new ApiRunner.Callback<>() {
                    @Override
                    public void onSuccess(List<String> tags) {
                        progress.setVisibility(View.GONE);
                        if (details != null) {
                            details.tags = tags;
                            bindTags(tags);
                        }
                    }

                    @Override
                    public void onError(String message, int code) {
                        progress.setVisibility(View.GONE);
                        if (code != 401 && code != 403) {
                            showError(message);
                        }
                    }
                });
    }

    // ---------------------------------------------------------------- заметки

    private void showNoteDialog(@Nullable ApiModels.NoteResponse existing) {
        View view = getLayoutInflater().inflate(R.layout.dialog_note, null);
        EditText etBody = view.findViewById(R.id.etNoteBody);
        CheckBox cbPinned = view.findViewById(R.id.cbNotePinned);
        if (existing != null) {
            etBody.setText(existing.body);
            etBody.setSelection(etBody.getText().length());
            cbPinned.setChecked(existing.pinned);
        }
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(existing == null ? "Новая заметка" : "Редактирование заметки")
                .setView(view)
                .setNegativeButton(R.string.dialog_cancel, null)
                .setPositiveButton(R.string.dialog_save, null)
                .create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String body = ValidationUtils.trim(etBody.getText().toString());
            if (body.isEmpty()) {
                showError("Текст заметки не может быть пустым.");
                return;
            }
            if (body.length() > 2000) {
                showError("Заметка не должна превышать 2000 символов.");
                return;
            }
            boolean pinned = cbPinned.isChecked();
            dialog.dismiss();
            progress.setVisibility(View.VISIBLE);
            ApiRunner.task(() -> {
                if (existing == null) {
                    return ApiRunner.execute(api.addNote(requestId,
                            new ApiModels.NoteRequest(body, pinned)));
                }
                return ApiRunner.execute(api.updateNote(requestId, existing.id,
                        new ApiModels.NoteRequest(body, pinned)));
            }, new ApiRunner.Callback<>() {
                @Override
                public void onSuccess(ApiModels.NoteResponse note) {
                    progress.setVisibility(View.GONE);
                    loadNotesOnly();
                }

                @Override
                public void onError(String message, int code) {
                    progress.setVisibility(View.GONE);
                    if (code != 401 && code != 403) {
                        showError(message);
                    }
                }
            });
        });
    }

    private void loadNotesOnly() {
        ApiRunner.task(() -> ApiRunner.execute(api.notes(requestId)),
                new ApiRunner.Callback<>() {
                    @Override
                    public void onSuccess(List<ApiModels.NoteResponse> notes) {
                        noteAdapter.setItems(notes);
                        tvNotesEmpty.setVisibility(notes == null || notes.isEmpty()
                                ? View.VISIBLE : View.GONE);
                    }

                    @Override
                    public void onError(String message, int code) {
                        if (code != 401 && code != 403) {
                            showError(message);
                        }
                    }
                });
    }

    @Override
    public void onEdit(ApiModels.NoteResponse note) {
        showNoteDialog(note);
    }

    @Override
    public void onDelete(ApiModels.NoteResponse note) {
        UiUtils.confirm(this, "Удалить заметку?", "Заметка будет удалена без возможности восстановления.",
                () -> {
                    progress.setVisibility(View.VISIBLE);
                    ApiRunner.task(() -> ApiRunner.execute(api.deleteNote(requestId, note.id)),
                            new ApiRunner.Callback<>() {
                                @Override
                                public void onSuccess(Void ignored) {
                                    progress.setVisibility(View.GONE);
                                    loadNotesOnly();
                                }

                                @Override
                                public void onError(String message, int code) {
                                    progress.setVisibility(View.GONE);
                                    if (code != 401 && code != 403) {
                                        showError(message);
                                    }
                                }
                            });
                });
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static final class Loaded {
        final ApiModels.RequestDetails details;
        final List<ApiModels.NoteResponse> notes;

        Loaded(ApiModels.RequestDetails details, List<ApiModels.NoteResponse> notes) {
            this.details = details;
            this.notes = notes;
        }
    }
}
