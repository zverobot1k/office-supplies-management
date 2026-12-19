package com.office.supplies.android.ui;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.office.supplies.android.R;
import com.office.supplies.android.model.ApiModels;
import com.office.supplies.android.net.ApiRunner;
import com.office.supplies.android.util.FormatUtils;
import com.office.supplies.android.util.ValidationUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Форма создания/редактирования заявки: сотрудник из справочника, дата, статус,
 * комментарий, теги и позиции с клиентской валидацией и расчётом итога.
 * При обновлении отправляется текущая версия записи.
 */
public final class RequestFormActivity extends BaseActivity {

    public static final String EXTRA_REQUEST_ID = "request_id";

    private static final BigDecimal MAX_PRICE = new BigDecimal("9999999.99");
    private static final int MAX_ITEMS = 100;

    private long requestId;
    private boolean editing;
    private boolean loading;
    private boolean saving;
    private boolean originalEditable = true;

    private MaterialToolbar toolbar;
    private Spinner spEmployee;
    private EditText etDate;
    private Spinner spStatus;
    private EditText etComment;
    private EditText etTags;
    private LinearLayout llItemsContainer;
    private MaterialButton btnAddItem;
    private MaterialButton btnSave;
    private TextView tvComputedTotal;
    private TextView tvFormError;
    private CircularProgressIndicator progress;

    private final List<ApiModels.EmployeeResponse> employees = new ArrayList<>();
    private final List<String> statusValues = new ArrayList<>();
    private final List<ItemEditor> itemEditors = new ArrayList<>();
    private ApiModels.RequestDetails originalDetails;
    private List<String> originalTags = new ArrayList<>();
    private String originalStatus = "NEW";
    private int version = 1;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!ensureSession()) {
            return;
        }
        if (!session.canEdit()) {
            showError("Создание и редактирование доступно ролям EDITOR и ADMIN.");
            finish();
            return;
        }
        requestId = getIntent().getLongExtra(EXTRA_REQUEST_ID, 0);
        editing = requestId > 0;
        setContentView(R.layout.activity_request_form);

        toolbar = findViewById(R.id.toolbar);
        spEmployee = findViewById(R.id.spEmployee);
        etDate = findViewById(R.id.etDate);
        spStatus = findViewById(R.id.spStatus);
        etComment = findViewById(R.id.etComment);
        etTags = findViewById(R.id.etTags);
        llItemsContainer = findViewById(R.id.llItemsContainer);
        btnAddItem = findViewById(R.id.btnAddItem);
        btnSave = findViewById(R.id.btnSaveRequest);
        tvComputedTotal = findViewById(R.id.tvComputedTotal);
        tvFormError = findViewById(R.id.tvFormError);
        progress = findViewById(R.id.progressForm);

        toolbar.setTitle(editing ? R.string.request_form_edit : R.string.request_form_create);
        toolbar.setNavigationIcon(android.R.drawable.ic_menu_close_clear_cancel);
        toolbar.setNavigationOnClickListener(view -> finish());

        etDate.setOnClickListener(view -> showDatePicker());
        btnAddItem.setOnClickListener(view -> {
            addItemEditor(null, true);
            updateComputedTotal();
        });
        btnSave.setOnClickListener(view -> save());

        loadInitialData();
    }

    private void loadInitialData() {
        loading = true;
        progress.setVisibility(View.VISIBLE);
        btnSave.setEnabled(false);
        int mode = editing ? 1 : 0;
        ApiRunner.task(() -> {
            Map<String, String> query = new HashMap<>();
            if (mode == 0) {
                query.put("active", "true");
            }
            List<ApiModels.EmployeeResponse> loadedEmployees =
                    ApiRunner.execute(api.employees(query));
            ApiModels.RequestDetails details = null;
            if (mode == 1) {
                details = ApiRunner.execute(api.requestDetails(requestId));
            }
            return new InitData(loadedEmployees, details);
        }, new ApiRunner.Callback<>() {
            @Override
            public void onSuccess(InitData data) {
                loading = false;
                progress.setVisibility(View.GONE);
                if (data.employees != null) {
                    employees.addAll(data.employees);
                }
                originalDetails = data.details;
                bindEmployees(data.details);
                bindForm(data.details);
                btnSave.setEnabled(originalEditable);
            }

            @Override
            public void onError(String message, int code) {
                loading = false;
                progress.setVisibility(View.GONE);
                btnSave.setEnabled(false);
                showError(message);
                if (code == 404) {
                    finish();
                }
            }
        });
    }

    private void bindEmployees(@Nullable ApiModels.RequestDetails details) {
        List<String> labels = new ArrayList<>();
        for (ApiModels.EmployeeResponse employee : employees) {
            labels.add(employee.fullName + " — " + FormatUtils.text(employee.department)
                    + (employee.active ? "" : " (неактивен)"));
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, labels);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spEmployee.setAdapter(adapter);
        if (details != null && details.request != null) {
            for (int i = 0; i < employees.size(); i++) {
                if (employees.get(i).id == details.request.employeeId) {
                    spEmployee.setSelection(i);
                    break;
                }
            }
        }
        boolean enabled = !editing && originalEditable;
        spEmployee.setEnabled(enabled);
    }

    private void bindForm(@Nullable ApiModels.RequestDetails details) {
        if (details == null || details.request == null) {
            etDate.setText(FormatUtils.todayIso());
            etComment.setText("");
            etTags.setText("");
            originalStatus = "NEW";
            statusValues.clear();
            statusValues.add("NEW");
            setStatusAdapter(0, false);
            addItemEditor(null, true);
            updateComputedTotal();
            return;
        }
        ApiModels.RequestResponse request = details.request;
        originalEditable = request.editable;
        etDate.setText(request.requestDate == null ? FormatUtils.todayIso() : request.requestDate);
        etDate.setEnabled(originalEditable);
        etComment.setText(request.comment == null ? "" : request.comment);
        etComment.setEnabled(originalEditable);
        etTags.setText(details.tags == null ? "" : String.join(", ", details.tags));
        etTags.setEnabled(originalEditable);
        originalTags = details.tags == null ? new ArrayList<>() : new ArrayList<>(details.tags);
        originalStatus = request.status == null ? "NEW" : request.status;
        version = request.version == null ? 1 : request.version;

        statusValues.clear();
        statusValues.add(originalStatus);
        if (request.allowedTransitions != null) {
            for (String transition : request.allowedTransitions) {
                if (transition != null && !transition.isBlank()
                        && !statusValues.contains(transition)) {
                    statusValues.add(transition);
                }
            }
        }
        setStatusAdapter(0, originalEditable && statusValues.size() > 1);

        llItemsContainer.removeAllViews();
        itemEditors.clear();
        if (request.items != null) {
            for (ApiModels.ItemResponse item : request.items) {
                addItemEditor(item, originalEditable);
            }
        }
        if (itemEditors.isEmpty()) {
            addItemEditor(null, originalEditable);
        }
        btnAddItem.setEnabled(originalEditable);
        btnAddItem.setVisibility(originalEditable ? View.VISIBLE : View.GONE);
        if (!originalEditable) {
            showError("Заявка в статусе «" + ValidationUtils.displayStatus(originalStatus)
                    + "» не редактируется.");
        }
        updateComputedTotal();
    }

    private void setStatusAdapter(int selectedIndex, boolean enabled) {
        List<String> labels = new ArrayList<>();
        for (String value : statusValues) {
            labels.add(ValidationUtils.displayStatus(value));
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, labels);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spStatus.setAdapter(adapter);
        spStatus.setSelection(selectedIndex);
        spStatus.setEnabled(enabled);
    }

    private void addItemEditor(@Nullable ApiModels.ItemResponse item, boolean enabled) {
        View view = LayoutInflater.from(this)
                .inflate(R.layout.view_request_item_editor, llItemsContainer, false);
        ItemEditor editor = new ItemEditor(view, item == null ? null : item.id);
        editor.name.setText(item == null || item.name == null ? "" : item.name);
        editor.category.setText(item == null || item.category == null ? "" : item.category);
        editor.quantity.setText(item == null || item.quantity <= 0
                ? "" : String.valueOf(item.quantity));
        editor.unit.setText(item == null || item.unit == null ? "" : item.unit);
        editor.price.setText(item == null || item.unitPrice == null
                ? "" : item.unitPrice.stripTrailingZeros().toPlainString());
        editor.setEnabled(enabled);
        editor.removeButton.setOnClickListener(v -> {
            if (itemEditors.size() <= 1) {
                showError("В заявке должна остаться хотя бы одна позиция.");
                return;
            }
            llItemsContainer.removeView(view);
            itemEditors.remove(editor);
            updateComputedTotal();
        });
        TextWatcher watcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                updateComputedTotal();
            }
        };
        editor.quantity.addTextChangedListener(watcher);
        editor.price.addTextChangedListener(watcher);
        itemEditors.add(editor);
        llItemsContainer.addView(view);
    }

    private void updateComputedTotal() {
        BigDecimal total = BigDecimal.ZERO;
        for (ItemEditor editor : itemEditors) {
            Integer quantity = ValidationUtils.parsePositiveInt(
                    editor.quantity.getText() == null ? null : editor.quantity.getText().toString(),
                    "Количество");
            BigDecimal price = ValidationUtils.parseMoney(editor.price.getText() == null
                    ? null : editor.price.getText().toString());
            if (quantity != null && price != null) {
                total = total.add(price.multiply(BigDecimal.valueOf(quantity)));
            }
        }
        tvComputedTotal.setText(getString(R.string.computed_total,
                FormatUtils.money(total.setScale(2, RoundingMode.HALF_UP))));
    }

    private void showDatePicker() {
        if (!etDate.isEnabled()) {
            return;
        }
        LocalDate initial = ValidationUtils.parseIsoDate(etDate.getText() == null
                ? null : etDate.getText().toString());
        if (initial == null) {
            initial = LocalDate.now();
        }
        DatePickerDialog dialog = new DatePickerDialog(this,
                (view, year, month, dayOfMonth) ->
                        etDate.setText(LocalDate.of(year, month + 1, dayOfMonth).toString()),
                initial.getYear(), initial.getMonthValue() - 1, initial.getDayOfMonth());
        dialog.show();
    }

    private void save() {
        if (saving || loading) {
            return;
        }
        hideError();

        if (!originalEditable) {
            showError("Заявка в этом статусе не редактируется.");
            return;
        }
        if (employees.isEmpty()) {
            showError("Нет доступных сотрудников для оформления заявки.");
            return;
        }
        int employeePos = spEmployee.getSelectedItemPosition();
        if (employeePos < 0 || employeePos >= employees.size()) {
            showError("Выберите сотрудника.");
            return;
        }
        ApiModels.EmployeeResponse selectedEmployee = employees.get(employeePos);
        if (!editing && !selectedEmployee.active) {
            showError("Нельзя создать заявку для неактивного сотрудника.");
            return;
        }

        LocalDate date = ValidationUtils.parseIsoDate(etDate.getText() == null
                ? null : etDate.getText().toString());
        if (date == null) {
            showError("Укажите дату в формате ГГГГ-ММ-ДД.");
            return;
        }
        String comment = ValidationUtils.trim(etComment.getText() == null
                ? null : etComment.getText().toString());
        if (comment.length() > 1000) {
            showError("Комментарий не должен превышать 1000 символов.");
            return;
        }

        int statusPos = spStatus.getSelectedItemPosition();
        if (statusPos < 0 || statusPos >= statusValues.size()) {
            showError("Выберите статус.");
            return;
        }
        String selectedStatus = statusValues.get(statusPos);

        List<String> tagErrors = new ArrayList<>();
        List<String> tags = ValidationUtils.parseTags(etTags.getText() == null
                ? null : etTags.getText().toString(), tagErrors);
        if (!tagErrors.isEmpty()) {
            showError(tagErrors.get(0));
            return;
        }

        if (itemEditors.isEmpty()) {
            showError("Добавьте хотя бы одну позицию заявки.");
            return;
        }
        if (itemEditors.size() > MAX_ITEMS) {
            showError("В заявке может быть не более " + MAX_ITEMS + " позиций.");
            return;
        }

        List<ApiModels.ItemRequest> inputs = new ArrayList<>();
        Set<String> uniqueNames = new HashSet<>();
        for (int i = 0; i < itemEditors.size(); i++) {
            ItemEditor editor = itemEditors.get(i);
            int number = i + 1;
            String name = ValidationUtils.trim(editor.name.getText() == null
                    ? null : editor.name.getText().toString());
            String category = ValidationUtils.trim(editor.category.getText() == null
                    ? null : editor.category.getText().toString());
            String unit = ValidationUtils.trim(editor.unit.getText() == null
                    ? null : editor.unit.getText().toString());
            String quantityText = ValidationUtils.trim(editor.quantity.getText() == null
                    ? null : editor.quantity.getText().toString());
            String priceText = ValidationUtils.trim(editor.price.getText() == null
                    ? null : editor.price.getText().toString());

            if (name.isEmpty() || name.length() > 200) {
                showError("Позиция " + number + ": укажите наименование до 200 символов.");
                return;
            }
            if (category.isEmpty() || category.length() > 100) {
                showError("Позиция " + number + ": укажите категорию до 100 символов.");
                return;
            }
            if (!uniqueNames.add(name.toLowerCase(Locale.ROOT))) {
                showError("Позиция «" + name + "» указана в заявке более одного раза.");
                return;
            }
            if (unit.isEmpty() || unit.length() > 20) {
                showError("Позиция " + number + ": укажите единицу измерения до 20 символов.");
                return;
            }
            Integer quantity = parseQuantity(quantityText);
            if (quantity == null) {
                showError("Позиция " + number + ": количество должно быть целым числом от 1 до 100000.");
                return;
            }
            BigDecimal price = ValidationUtils.parseMoney(priceText);
            if (price == null || price.compareTo(MAX_PRICE) > 0) {
                showError("Позиция " + number + ": цена должна быть от 0 до 9 999 999,99.");
                return;
            }
            if (price.stripTrailingZeros().scale() > 2) {
                showError("Позиция " + number + ": цена может иметь не более двух знаков после запятой.");
                return;
            }
            inputs.add(new ApiModels.ItemRequest(name, category, quantity, unit,
                    price.setScale(2, RoundingMode.HALF_UP)));
        }

        final long employeeId = selectedEmployee.id;
        final String commentValue = comment.isEmpty() ? null : comment;
        final String statusValue = selectedStatus;
        setSaving(true);

        ApiRunner.task(() -> {
            if (!editing) {
                ApiModels.RequestResponse created = ApiRunner.execute(api.createRequest(
                        new ApiModels.RequestCreateRequest(employeeId, date.toString(),
                                commentValue, inputs)));
                for (String tag : tags) {
                    ApiRunner.execute(api.addTag(created.id, new ApiModels.TagRequest(tag)));
                }
                if (!"NEW".equals(statusValue)) {
                    ApiRunner.execute(api.changeRequestStatus(created.id,
                            new ApiModels.StatusChangeRequest(statusValue)));
                }
                return created.id;
            }

            // Обновление заголовка с передачей текущей версии записи.
            ApiRunner.execute(api.updateRequest(requestId,
                    new ApiModels.RequestHeaderRequest(date.toString(), commentValue, version)));
            synchronizeItems(inputs);
            if (!statusValue.equals(originalStatus)) {
                ApiRunner.execute(api.changeRequestStatus(requestId,
                        new ApiModels.StatusChangeRequest(statusValue)));
            }
            synchronizeTags(tags);
            return requestId;
        }, new ApiRunner.Callback<>() {
            @Override
            public void onSuccess(Long id) {
                setSaving(false);
                showToast(editing ? "Заявка сохранена." : "Заявка создана.");
                finish();
            }

            @Override
            public void onError(String message, int code) {
                setSaving(false);
                if (code != 401 && code != 403) {
                    showError(message);
                }
            }
        });
    }

    private void synchronizeItems(List<ApiModels.ItemRequest> inputs)
            throws ApiRunner.ApiException {
        Map<Long, ApiModels.ItemResponse> originals = new LinkedHashMap<>();
        if (originalDetails != null && originalDetails.request != null
                && originalDetails.request.items != null) {
            for (ApiModels.ItemResponse item : originalDetails.request.items) {
                originals.put(item.id, item);
            }
        }
        Set<Long> keptIds = new HashSet<>();
        for (int i = 0; i < itemEditors.size(); i++) {
            ItemEditor editor = itemEditors.get(i);
            ApiModels.ItemRequest input = inputs.get(i);
            if (editor.existingId == null) {
                ApiModels.ItemResponse created = ApiRunner.execute(
                        api.addRequestItem(requestId, input));
                editor.existingId = created == null ? null : created.id;
            } else {
                keptIds.add(editor.existingId);
                ApiModels.ItemResponse old = originals.get(editor.existingId);
                if (old == null || changed(old, input)) {
                    ApiRunner.execute(api.updateRequestItem(requestId, editor.existingId, input));
                }
            }
        }
        for (Long originalId : originals.keySet()) {
            if (!keptIds.contains(originalId)) {
                ApiRunner.execute(api.deleteRequestItem(requestId, originalId));
            }
        }
    }

    private void synchronizeTags(List<String> tags) throws ApiRunner.ApiException {
        for (String tag : tags) {
            if (!containsIgnoreCase(originalTags, tag)) {
                ApiRunner.execute(api.addTag(requestId, new ApiModels.TagRequest(tag)));
            }
        }
        for (String oldTag : originalTags) {
            if (!containsIgnoreCase(tags, oldTag)) {
                ApiRunner.execute(api.removeTag(requestId, oldTag));
            }
        }
    }

    private static boolean containsIgnoreCase(List<String> values, String target) {
        for (String value : values) {
            if (value != null && value.equalsIgnoreCase(target)) {
                return true;
            }
        }
        return false;
    }

    private static boolean changed(ApiModels.ItemResponse old, ApiModels.ItemRequest input) {
        if (!safeEquals(old.name, input.name)
                || !safeEquals(old.category, input.category)
                || old.quantity != input.quantity
                || !safeEquals(old.unit, input.unit)) {
            return true;
        }
        return old.unitPrice == null || input.unitPrice == null
                || old.unitPrice.compareTo(input.unitPrice) != 0;
    }

    private static boolean safeEquals(String left, String right) {
        return left == null ? right == null : left.equals(right);
    }

    private static Integer parseQuantity(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            int value = Integer.parseInt(text.trim());
            return value >= 1 && value <= 100_000 ? value : null;
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private void setSaving(boolean value) {
        saving = value;
        btnSave.setEnabled(!value && originalEditable);
        btnSave.setText(value ? getString(R.string.loading) : getString(R.string.save_button));
        progress.setVisibility(value ? View.VISIBLE : View.GONE);
    }

    @Override
    protected void showError(String message) {
        tvFormError.setText(message);
        tvFormError.setVisibility(View.VISIBLE);
    }

    private void hideError() {
        tvFormError.setVisibility(View.GONE);
    }

    private void showToast(String message) {
        android.widget.Toast.makeText(this, message, android.widget.Toast.LENGTH_LONG).show();
    }

    private final class ItemEditor {
        final View view;
        final EditText name;
        final EditText category;
        final EditText quantity;
        final EditText unit;
        final EditText price;
        final MaterialButton removeButton;
        Long existingId;

        ItemEditor(View view, Long existingId) {
            this.view = view;
            this.existingId = existingId;
            this.name = view.findViewById(R.id.etItemName);
            this.category = view.findViewById(R.id.etItemCategory);
            this.quantity = view.findViewById(R.id.etItemQuantity);
            this.unit = view.findViewById(R.id.etItemUnit);
            this.price = view.findViewById(R.id.etItemPrice);
            this.removeButton = view.findViewById(R.id.btnRemoveItem);
        }

        void setEnabled(boolean enabled) {
            name.setEnabled(enabled);
            category.setEnabled(enabled);
            quantity.setEnabled(enabled);
            unit.setEnabled(enabled);
            price.setEnabled(enabled);
            removeButton.setEnabled(enabled);
            removeButton.setVisibility(enabled ? View.VISIBLE : View.GONE);
        }
    }

    private static final class InitData {
        final List<ApiModels.EmployeeResponse> employees;
        final ApiModels.RequestDetails details;

        InitData(List<ApiModels.EmployeeResponse> employees, ApiModels.RequestDetails details) {
            this.employees = employees;
            this.details = details;
        }
    }
}
