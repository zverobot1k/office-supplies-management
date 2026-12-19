package com.office.supplies.android.ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.office.supplies.android.R;
import com.office.supplies.android.model.ApiModels;
import com.office.supplies.android.net.ApiRunner;
import com.office.supplies.android.ui.adapter.RequestAdapter;
import com.office.supplies.android.util.ValidationUtils;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import okhttp3.ResponseBody;

/**
 * Список заявок: серверная пагинация, поиск, умный фильтр, SwipeRefresh,
 * множественный выбор, массовые операции, CSV-импорт и экспорт.
 */
public final class RequestListActivity extends BaseActivity implements RequestAdapter.Listener {

    private static final int PAGE_SIZE = 20;
    private static final long MAX_CSV_BYTES = 5L * 1024 * 1024;

    private static final String[] STATUS_LABELS = {
            "Все статусы", "Новая", "Согласована", "Отклонена", "Выполнена", "Отменена"
    };
    private static final String[] STATUS_VALUES = {
            null, "NEW", "APPROVED", "REJECTED", "COMPLETED", "CANCELLED"
    };
    private static final String[] EDITABLE_STATUS_LABELS = {
            "Новая", "Согласована", "Отклонена", "Выполнена", "Отменена"
    };
    private static final String[] EDITABLE_STATUS_VALUES = {
            "NEW", "APPROVED", "REJECTED", "COMPLETED", "CANCELLED"
    };
    private static final String[] ARCHIVED_LABELS = {
            "Все записи", "Активные", "Архивные"
    };

    private EditText etSearch;
    private TextView tvEmpty;
    private TextView tvActiveFilters;
    private TextView tvSelectionCount;
    private MaterialButton btnClearFilters;
    private MaterialButton btnSelectAll;
    private MaterialButton btnClearSelection;
    private MaterialButton btnBulkActions;
    private SwipeRefreshLayout swipe;
    private RecyclerView recyclerView;
    private LinearProgressIndicator progressPage;
    private RequestAdapter adapter;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean loading;
    private boolean hasMore = true;
    private int currentPage = 0;
    private int generation = 0;
    private boolean firstResume = true;

    private String statusFilter;
    private Boolean archivedFilter;
    private String tagFilter;
    private BigDecimal minTotalFilter;
    private BigDecimal maxTotalFilter;

    private ActivityResultLauncher<Intent> exportLauncher;
    private ActivityResultLauncher<Intent> importLauncher;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!ensureSession()) {
            return;
        }
        setContentView(R.layout.activity_request_list);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationIcon(android.R.drawable.ic_menu_revert);
        toolbar.setNavigationOnClickListener(view -> finish());
        toolbar.inflateMenu(R.menu.menu_requests);
        toolbar.getMenu().findItem(R.id.action_create_request).setVisible(session.canEdit());
        toolbar.getMenu().findItem(R.id.action_import_csv).setVisible(session.canEdit());
        toolbar.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (id == R.id.action_create_request) {
                startActivity(new Intent(this, RequestFormActivity.class));
                return true;
            }
            if (id == R.id.action_import_csv) {
                launchImportPicker();
                return true;
            }
            if (id == R.id.action_export_csv) {
                launchExportPicker();
                return true;
            }
            return false;
        });

        etSearch = findViewById(R.id.etSearch);
        tvEmpty = findViewById(R.id.tvEmptyRequests);
        tvActiveFilters = findViewById(R.id.tvActiveFilters);
        tvSelectionCount = findViewById(R.id.tvSelectionCount);
        btnClearFilters = findViewById(R.id.btnClearFilters);
        btnSelectAll = findViewById(R.id.btnSelectAll);
        btnClearSelection = findViewById(R.id.btnClearSelection);
        btnBulkActions = findViewById(R.id.btnBulkActions);
        swipe = findViewById(R.id.swipeRequests);
        recyclerView = findViewById(R.id.rvRequests);
        progressPage = findViewById(R.id.progressPage);
        MaterialButton btnFilters = findViewById(R.id.btnFilters);

        adapter = new RequestAdapter(this, session.canEdit());
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(adapter);
        recyclerView.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(RecyclerView rv, int dx, int dy) {
                if (dy <= 0 || loading || !hasMore) {
                    return;
                }
                LinearLayoutManager layout = (LinearLayoutManager) rv.getLayoutManager();
                if (layout != null && layout.findLastVisibleItemPosition()
                        >= adapter.getItemCount() - 4) {
                    loadPage(currentPage + 1, false, generation);
                }
            }
        });

        swipe.setOnRefreshListener(() -> reload());
        btnFilters.setOnClickListener(view -> showFilterDialog());
        btnClearFilters.setOnClickListener(view -> clearFilters());
        btnSelectAll.setOnClickListener(view -> {
            adapter.selectAllLoaded();
            updateSelectionUi();
        });
        btnClearSelection.setOnClickListener(view -> {
            adapter.clearSelection();
            updateSelectionUi();
        });
        btnBulkActions.setOnClickListener(view -> showBulkDialog());

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                handler.removeCallbacks(searchRunnable);
                handler.postDelayed(searchRunnable, 400);
            }
        });
        etSearch.setOnEditorActionListener((view, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                hideKeyboard();
                handler.removeCallbacks(searchRunnable);
                reload();
                return true;
            }
            return false;
        });

        exportLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(), result -> {
                    if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null
                            && result.getData().getData() != null) {
                        exportToUri(result.getData().getData());
                    }
                });
        importLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(), result -> {
                    if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null
                            && result.getData().getData() != null) {
                        importFromUri(result.getData().getData());
                    }
                });

        updateActiveFilters();
        reload();
    }

    private final Runnable searchRunnable = this::reload;

    @Override
    protected void onResume() {
        super.onResume();
        if (adapter == null) {
            return;
        }
        if (firstResume) {
            firstResume = false;
            return;
        }
        reload();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private void reload() {
        generation++;
        loading = false;
        hasMore = true;
        adapter.clearSelection();
        updateSelectionUi();
        loadPage(0, true, generation);
    }

    private void loadPage(int page, boolean reset, int requestGeneration) {
        if (loading && !reset) {
            return;
        }
        loading = true;
        if (reset) {
            progressPage.setVisibility(View.VISIBLE);
        }
        Map<String, String> query = buildQuery(page, true);
        ApiRunner.task(() -> ApiRunner.execute(api.requestPage(query)),
                new ApiRunner.Callback<>() {
                    @Override
                    public void onSuccess(ApiModels.PageResponse<ApiModels.RequestListItem> data) {
                        if (requestGeneration != generation) {
                            return;
                        }
                        loading = false;
                        progressPage.setVisibility(View.GONE);
                        swipe.setRefreshing(false);
                        currentPage = page;
                        List<ApiModels.RequestListItem> content = data == null || data.content == null
                                ? new ArrayList<>() : data.content;
                        if (reset) {
                            adapter.setItems(content);
                        } else {
                            adapter.appendItems(content);
                        }
                        int totalPages = data == null ? 0 : data.totalPages;
                        hasMore = page + 1 < totalPages;
                        tvEmpty.setVisibility(adapter.getItemCount() == 0
                                ? View.VISIBLE : View.GONE);
                        updateSelectionUi();
                    }

                    @Override
                    public void onError(String message, int code) {
                        if (requestGeneration != generation) {
                            return;
                        }
                        loading = false;
                        progressPage.setVisibility(View.GONE);
                        swipe.setRefreshing(false);
                        if (code != 401 && code != 403) {
                            showError(message);
                        }
                    }
                });
    }

    private Map<String, String> buildQuery(int page, boolean paging) {
        Map<String, String> query = new LinkedHashMap<>();
        String text = ValidationUtils.trim(etSearch.getText() == null ? null
                : etSearch.getText().toString());
        if (!text.isEmpty()) {
            query.put("query", text);
        }
        if (statusFilter != null) {
            query.put("status", statusFilter);
        }
        if (archivedFilter != null) {
            query.put("archived", String.valueOf(archivedFilter));
        }
        if (tagFilter != null && !tagFilter.isBlank()) {
            query.put("tag", tagFilter);
        }
        if (minTotalFilter != null) {
            query.put("minTotal", minTotalFilter.toPlainString());
        }
        if (maxTotalFilter != null) {
            query.put("maxTotal", maxTotalFilter.toPlainString());
        }
        if (paging) {
            query.put("page", String.valueOf(page));
            query.put("size", String.valueOf(PAGE_SIZE));
            query.put("sortBy", "DATE");
            query.put("direction", "DESC");
        }
        return query;
    }

    // ------------------------------------------------------------- фильтрация

    private void showFilterDialog() {
        View view = getLayoutInflater().inflate(R.layout.dialog_filter, null);
        Spinner spStatus = view.findViewById(R.id.spFilterStatus);
        Spinner spArchived = view.findViewById(R.id.spFilterArchived);
        EditText etTag = view.findViewById(R.id.etFilterTag);
        EditText etMin = view.findViewById(R.id.etFilterMinTotal);
        EditText etMax = view.findViewById(R.id.etFilterMaxTotal);

        spStatus.setAdapter(simpleAdapter(STATUS_LABELS));
        spArchived.setAdapter(simpleAdapter(ARCHIVED_LABELS));
        selectSpinner(spStatus, STATUS_VALUES, statusFilter);
        selectSpinner(spArchived, new String[]{"ALL", "false", "true"},
                archivedFilter == null ? "ALL" : String.valueOf(archivedFilter));
        etTag.setText(tagFilter == null ? "" : tagFilter);
        etMin.setText(minTotalFilter == null ? "" : minTotalFilter.toPlainString());
        etMax.setText(maxTotalFilter == null ? "" : maxTotalFilter.toPlainString());

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.dialog_filter_title)
                .setView(view)
                .setNegativeButton(R.string.dialog_cancel, null)
                .setPositiveButton(R.string.dialog_apply, null)
                .create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String minText = ValidationUtils.trim(etMin.getText().toString());
            String maxText = ValidationUtils.trim(etMax.getText().toString());
            BigDecimal min = minText.isEmpty() ? null : ValidationUtils.parseMoney(minText);
            BigDecimal max = maxText.isEmpty() ? null : ValidationUtils.parseMoney(maxText);
            if (!minText.isEmpty() && min == null) {
                showError("Некорректная минимальная сумма.");
                return;
            }
            if (!maxText.isEmpty() && max == null) {
                showError("Некорректная максимальная сумма.");
                return;
            }
            if (min != null && max != null && min.compareTo(max) > 0) {
                showError("Минимальная сумма больше максимальной.");
                return;
            }
            String tag = ValidationUtils.trim(etTag.getText().toString());
            if (!tag.isEmpty() && !ValidationUtils.isValidTag(tag)) {
                showError("Некорректный тег фильтра.");
                return;
            }
            int statusPos = spStatus.getSelectedItemPosition();
            statusFilter = statusPos <= 0 ? null : STATUS_VALUES[statusPos];
            int archivedPos = spArchived.getSelectedItemPosition();
            archivedFilter = archivedPos == 1 ? Boolean.FALSE
                    : archivedPos == 2 ? Boolean.TRUE : null;
            tagFilter = tag.isEmpty() ? null : tag;
            minTotalFilter = min;
            maxTotalFilter = max;
            updateActiveFilters();
            dialog.dismiss();
            reload();
        });
    }

    private void clearFilters() {
        statusFilter = null;
        archivedFilter = null;
        tagFilter = null;
        minTotalFilter = null;
        maxTotalFilter = null;
        updateActiveFilters();
        reload();
    }

    private void updateActiveFilters() {
        List<String> parts = new ArrayList<>();
        if (statusFilter != null) {
            parts.add("Статус: " + ValidationUtils.displayStatus(statusFilter));
        }
        if (archivedFilter != null) {
            parts.add(archivedFilter ? "Архивные" : "Активные");
        }
        if (tagFilter != null) {
            parts.add("Тег: " + tagFilter);
        }
        if (minTotalFilter != null) {
            parts.add("Сумма от " + minTotalFilter.toPlainString());
        }
        if (maxTotalFilter != null) {
            parts.add("Сумма до " + maxTotalFilter.toPlainString());
        }
        boolean hasFilters = !parts.isEmpty();
        tvActiveFilters.setText("Фильтры: " + String.join(" • ", parts));
        tvActiveFilters.setVisibility(hasFilters ? View.VISIBLE : View.GONE);
        btnClearFilters.setVisibility(hasFilters ? View.VISIBLE : View.GONE);
    }

    private ArrayAdapter<String> simpleAdapter(String[] values) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, values);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        return adapter;
    }

    private void selectSpinner(Spinner spinner, String[] values, String selected) {
        if (selected == null) {
            spinner.setSelection(0);
            return;
        }
        for (int i = 0; i < values.length; i++) {
            if (selected.equals(values[i])) {
                spinner.setSelection(i);
                return;
            }
        }
    }

    // ------------------------------------------------------ выбор и массовые

    @Override
    public void onRequestClick(ApiModels.RequestListItem item) {
        Intent intent = new Intent(this, RequestDetailActivity.class);
        intent.putExtra(RequestDetailActivity.EXTRA_REQUEST_ID, item.id);
        startActivity(intent);
    }

    @Override
    public void onSelectionChanged() {
        updateSelectionUi();
    }

    private void updateSelectionUi() {
        int count = adapter == null ? 0 : adapter.getSelectedCount();
        boolean hasSelection = count > 0;
        tvSelectionCount.setText(getString(R.string.selection_count, count));
        int visibility = hasSelection ? View.VISIBLE : View.GONE;
        findViewById(R.id.selectionBar).setVisibility(visibility);
        btnBulkActions.setVisibility(visibility);
    }

    private void showBulkDialog() {
        List<Long> ids = adapter.getSelectedIds();
        if (ids.isEmpty()) {
            showError("Выберите хотя бы одну заявку.");
            return;
        }
        View view = getLayoutInflater().inflate(R.layout.dialog_bulk, null);
        RadioGroup group = view.findViewById(R.id.rgBulk);
        Spinner spStatus = view.findViewById(R.id.spBulkStatus);
        EditText etTag = view.findViewById(R.id.etBulkTag);
        View tagLayout = (View) etTag.getParent();

        spStatus.setAdapter(simpleAdapter(EDITABLE_STATUS_LABELS));
        Runnable refreshFields = () -> {
            int checked = group.getCheckedRadioButtonId();
            spStatus.setVisibility(checked == R.id.rbBulkStatus ? View.VISIBLE : View.GONE);
            tagLayout.setVisibility(checked == R.id.rbBulkAddTag
                    || checked == R.id.rbBulkRemoveTag ? View.VISIBLE : View.GONE);
        };
        group.setOnCheckedChangeListener((radioGroup, checkedId) -> refreshFields.run());
        refreshFields.run();

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.bulk_title)
                .setView(view)
                .setNegativeButton(R.string.dialog_cancel, null)
                .setPositiveButton(R.string.bulk_run, null)
                .create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            int checked = group.getCheckedRadioButtonId();
            String tag = ValidationUtils.trim(etTag.getText().toString());
            if ((checked == R.id.rbBulkAddTag || checked == R.id.rbBulkRemoveTag)
                    && (tag.isEmpty() || !ValidationUtils.isValidTag(tag))) {
                showError("Введите корректный тег (до 50 символов: буквы, цифры, пробел, дефис, подчёркивание).");
                return;
            }
            if (checked == -1) {
                showError("Выберите операцию.");
                return;
            }
            String status = EDITABLE_STATUS_VALUES[spStatus.getSelectedItemPosition()];
            dialog.dismiss();
            runBulk(ids, checked, status, tag);
        });
    }

    private void runBulk(List<Long> ids, int actionId, String status, String tag) {
        progressPage.setVisibility(View.VISIBLE);
        ApiRunner.task(() -> {
            if (actionId == R.id.rbBulkArchive) {
                return ApiRunner.execute(api.bulkArchive(new ApiModels.BulkIdsRequest(ids)));
            }
            if (actionId == R.id.rbBulkRestore) {
                return ApiRunner.execute(api.bulkRestore(new ApiModels.BulkIdsRequest(ids)));
            }
            if (actionId == R.id.rbBulkStatus) {
                return ApiRunner.execute(api.bulkStatus(
                        new ApiModels.BulkStatusRequest(ids, status)));
            }
            if (actionId == R.id.rbBulkAddTag) {
                return ApiRunner.execute(api.bulkAddTag(
                        new ApiModels.BulkTagRequest(ids, tag)));
            }
            return ApiRunner.execute(api.bulkRemoveTag(new ApiModels.BulkTagRequest(ids, tag)));
        }, new ApiRunner.Callback<>() {
            @Override
            public void onSuccess(ApiModels.BulkResult result) {
                progressPage.setVisibility(View.GONE);
                showBulkResult(result);
                adapter.clearSelection();
                updateSelectionUi();
                reload();
            }

            @Override
            public void onError(String message, int code) {
                progressPage.setVisibility(View.GONE);
                if (code != 401 && code != 403) {
                    showError(message);
                }
            }
        });
    }

    private void showBulkResult(ApiModels.BulkResult result) {
        StringBuilder message = new StringBuilder();
        message.append("Успешно: ").append(result == null ? 0 : result.success)
                .append("\nОшибок: ").append(result == null ? 0 : result.failed);
        if (result != null && result.errors != null && !result.errors.isEmpty()) {
            message.append('\n');
            int limit = Math.min(result.errors.size(), 10);
            for (int i = 0; i < limit; i++) {
                ApiModels.BulkError error = result.errors.get(i);
                message.append("\n• #").append(error.id).append(": ").append(error.message);
            }
            if (result.errors.size() > limit) {
                message.append("\n… и ещё ").append(result.errors.size() - limit);
            }
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.bulk_title)
                .setMessage(message.toString())
                .setPositiveButton(R.string.dialog_ok, null)
                .show();
    }

    // ------------------------------------------------------------------ CSV

    private void launchExportPicker() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("text/csv");
        intent.putExtra(Intent.EXTRA_TITLE, "requests.csv");
        exportLauncher.launch(intent);
    }

    private void exportToUri(Uri uri) {
        Map<String, String> query = buildQuery(0, false);
        progressPage.setVisibility(View.VISIBLE);
        ApiRunner.task(() -> {
            ResponseBody body = ApiRunner.execute(api.exportCsv(query));
            byte[] bytes = body.bytes();
            try (OutputStream output = getContentResolver().openOutputStream(uri)) {
                if (output == null) {
                    throw new IllegalStateException("Не удалось открыть файл для записи.");
                }
                output.write(bytes);
                output.flush();
            }
            return bytes.length;
        }, new ApiRunner.Callback<>() {
            @Override
            public void onSuccess(Integer bytes) {
                progressPage.setVisibility(View.GONE);
                new MaterialAlertDialogBuilder(RequestListActivity.this)
                        .setTitle("Экспорт CSV")
                        .setMessage("Файл сохранён (" + bytes + " байт).")
                        .setPositiveButton(R.string.dialog_ok, null)
                        .show();
            }

            @Override
            public void onError(String message, int code) {
                progressPage.setVisibility(View.GONE);
                if (code != 401 && code != 403) {
                    showError(message);
                }
            }
        });
    }

    private void launchImportPicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        importLauncher.launch(intent);
    }

    private void importFromUri(Uri uri) {
        String fileName = displayName(uri);
        if (fileName == null || fileName.isBlank()) {
            fileName = "import.csv";
        }
        final String finalName = fileName;
        progressPage.setVisibility(View.VISIBLE);
        ApiRunner.task(() -> {
            byte[] bytes = readBytes(uri);
            ApiModels.ImportValidation validation = ApiRunner.execute(
                    api.validateCsv(filePart(bytes, finalName)));
            return new ImportPayload(bytes, finalName, validation);
        }, new ApiRunner.Callback<>() {
            @Override
            public void onSuccess(ImportPayload payload) {
                progressPage.setVisibility(View.GONE);
                showImportValidation(payload);
            }

            @Override
            public void onError(String message, int code) {
                progressPage.setVisibility(View.GONE);
                if (code != 401 && code != 403) {
                    showError(message);
                }
            }
        });
    }

    private void showImportValidation(ImportPayload payload) {
        ApiModels.ImportValidation validation = payload.validation;
        StringBuilder message = new StringBuilder();
        message.append("Всего строк: ").append(validation.totalRows)
                .append("\nКорректных: ").append(validation.validRows)
                .append("\nС ошибками: ").append(validation.invalidRows);
        if (validation.errors != null && !validation.errors.isEmpty()) {
            int limit = Math.min(validation.errors.size(), 15);
            for (int i = 0; i < limit; i++) {
                ApiModels.ImportRowError error = validation.errors.get(i);
                message.append("\n• строка ").append(error.row).append(": ").append(error.message);
            }
            if (validation.errors.size() > limit) {
                message.append("\n… и ещё ").append(validation.errors.size() - limit);
            }
        }
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(this)
                .setTitle("Проверка CSV")
                .setMessage(message.toString())
                .setNegativeButton(R.string.dialog_close, null);
        if (validation.invalidRows == 0) {
            builder.setPositiveButton(R.string.dialog_import, (dialog, which) -> confirmImport(payload));
        }
        builder.show();
    }

    private void confirmImport(ImportPayload payload) {
        progressPage.setVisibility(View.VISIBLE);
        ApiRunner.task(() -> ApiRunner.execute(
                        api.importCsv(filePart(payload.bytes, payload.fileName))),
                new ApiRunner.Callback<>() {
                    @Override
                    public void onSuccess(ApiModels.ImportResult result) {
                        progressPage.setVisibility(View.GONE);
                        StringBuilder message = new StringBuilder();
                        message.append("Импортировано заявок: ").append(result.imported)
                                .append("\nОшибок: ").append(result.failed);
                        if (result.errors != null && !result.errors.isEmpty()) {
                            int limit = Math.min(result.errors.size(), 10);
                            for (int i = 0; i < limit; i++) {
                                ApiModels.ImportRowError error = result.errors.get(i);
                                message.append("\n• строка ").append(error.row)
                                        .append(": ").append(error.message);
                            }
                        }
                        new MaterialAlertDialogBuilder(RequestListActivity.this)
                                .setTitle("Импорт CSV")
                                .setMessage(message.toString())
                                .setPositiveButton(R.string.dialog_ok, null)
                                .show();
                        reload();
                    }

                    @Override
                    public void onError(String message, int code) {
                        progressPage.setVisibility(View.GONE);
                        if (code != 401 && code != 403) {
                            showError(message);
                        }
                    }
                });
    }

    private static MultipartBody.Part filePart(byte[] bytes, String fileName) {
        RequestBody requestBody = RequestBody.create(bytes, MediaType.parse("text/csv"));
        return MultipartBody.Part.createFormData("file", fileName, requestBody);
    }

    private byte[] readBytes(Uri uri) throws Exception {
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            if (input == null) {
                throw new IllegalStateException("Не удалось открыть выбранный файл.");
            }
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int total = 0;
            int read;
            while ((read = input.read(buffer)) != -1) {
                total += read;
                if (total > MAX_CSV_BYTES) {
                    throw new IllegalStateException("CSV-файл не должен превышать 5 МБ.");
                }
                output.write(buffer, 0, read);
            }
            if (total == 0) {
                throw new IllegalStateException("Выбранный файл пуст.");
            }
            return output.toByteArray();
        }
    }

    private String displayName(Uri uri) {
        try (Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (index >= 0) {
                    return cursor.getString(index);
                }
            }
        } catch (RuntimeException ignored) {
            // имя не критично — используем значение по умолчанию
        }
        return null;
    }

    private void hideKeyboard() {
        View focus = getCurrentFocus();
        if (focus != null) {
            InputMethodManager manager = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (manager != null) {
                manager.hideSoftInputFromWindow(focus.getWindowToken(), 0);
            }
        }
    }

    private static final class ImportPayload {
        final byte[] bytes;
        final String fileName;
        final ApiModels.ImportValidation validation;

        ImportPayload(byte[] bytes, String fileName, ApiModels.ImportValidation validation) {
            this.bytes = bytes;
            this.fileName = fileName;
            this.validation = validation;
        }
    }
}
