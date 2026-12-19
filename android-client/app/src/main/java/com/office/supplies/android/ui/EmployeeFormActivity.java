package com.office.supplies.android.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.office.supplies.android.R;
import com.office.supplies.android.model.ApiModels;
import com.office.supplies.android.net.ApiRunner;
import com.office.supplies.android.util.ValidationUtils;

/**
 * Форма справочника сотрудников (создание/редактирование). Доступна только ADMIN.
 */
public final class EmployeeFormActivity extends BaseActivity {

    public static final String EXTRA_EMPLOYEE_ID = "employee_id";

    private long employeeId;
    private boolean editing;
    private EditText etFullName;
    private EditText etEmail;
    private EditText etDepartment;
    private EditText etPosition;
    private TextView tvError;
    private MaterialButton btnSave;
    private CircularProgressIndicator progress;
    private boolean saving;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!ensureAdmin()) {
            return;
        }
        employeeId = getIntent().getLongExtra(EXTRA_EMPLOYEE_ID, 0);
        editing = employeeId > 0;
        setContentView(R.layout.activity_employee_form);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle(editing ? R.string.employee_form_edit : R.string.employee_form_create);
        toolbar.setNavigationIcon(android.R.drawable.ic_menu_close_clear_cancel);
        toolbar.setNavigationOnClickListener(view -> finish());

        etFullName = findViewById(R.id.etEmployeeFullName);
        etEmail = findViewById(R.id.etEmployeeEmail);
        etDepartment = findViewById(R.id.etEmployeeDepartment);
        etPosition = findViewById(R.id.etEmployeePosition);
        tvError = findViewById(R.id.tvEmployeeFormError);
        btnSave = findViewById(R.id.btnSaveEmployee);
        progress = findViewById(R.id.progressEmployeeForm);

        btnSave.setOnClickListener(view -> save());
        if (editing) {
            loadEmployee();
        }
    }

    private void loadEmployee() {
        progress.setVisibility(View.VISIBLE);
        btnSave.setEnabled(false);
        ApiRunner.task(() -> ApiRunner.execute(api.employee(employeeId)),
                new ApiRunner.Callback<>() {
                    @Override
                    public void onSuccess(ApiModels.EmployeeResponse employee) {
                        progress.setVisibility(View.GONE);
                        btnSave.setEnabled(true);
                        etFullName.setText(employee.fullName);
                        etEmail.setText(employee.email);
                        etDepartment.setText(employee.department);
                        etPosition.setText(employee.position);
                    }

                    @Override
                    public void onError(String message, int code) {
                        progress.setVisibility(View.GONE);
                        showError(message);
                    }
                });
    }

    private void save() {
        if (saving) {
            return;
        }
        hideError();
        String fullName = ValidationUtils.trim(etFullName.getText().toString());
        String email = ValidationUtils.trim(etEmail.getText().toString());
        String department = ValidationUtils.trim(etDepartment.getText().toString());
        String position = ValidationUtils.trim(etPosition.getText().toString());

        String error = ValidationUtils.validateRequired(fullName, "ФИО", 2, 150);
        if (error == null) {
            error = ValidationUtils.validateEmail(email);
        }
        if (error == null) {
            error = ValidationUtils.validateRequired(department, "Отдел", 2, 100);
        }
        if (error == null) {
            error = ValidationUtils.validateRequired(position, "Должность", 2, 100);
        }
        if (error != null) {
            showError(error);
            return;
        }

        setSaving(true);
        ApiModels.EmployeeRequest request = new ApiModels.EmployeeRequest(
                fullName, email, department, position);
        ApiRunner.task(() -> editing
                        ? ApiRunner.execute(api.updateEmployee(employeeId, request))
                        : ApiRunner.execute(api.createEmployee(request)),
                new ApiRunner.Callback<>() {
                    @Override
                    public void onSuccess(ApiModels.EmployeeResponse data) {
                        setSaving(false);
                        android.widget.Toast.makeText(EmployeeFormActivity.this,
                                editing ? "Сотрудник обновлён." : "Сотрудник добавлен.",
                                android.widget.Toast.LENGTH_LONG).show();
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

    private void setSaving(boolean value) {
        saving = value;
        btnSave.setEnabled(!value);
        progress.setVisibility(value ? View.VISIBLE : View.GONE);
    }

    @Override
    protected void showError(String message) {
        tvError.setText(message);
        tvError.setVisibility(View.VISIBLE);
    }

    private void hideError() {
        tvError.setVisibility(View.GONE);
    }
}
