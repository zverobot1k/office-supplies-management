package com.office.supplies.android.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.office.supplies.android.R;
import com.office.supplies.android.model.ApiModels;
import com.office.supplies.android.net.ApiClient;
import com.office.supplies.android.net.ApiRunner;
import com.office.supplies.android.net.OfficeSuppliesApi;
import com.office.supplies.android.security.SessionManager;
import com.office.supplies.android.util.UiUtils;
import com.office.supplies.android.util.ValidationUtils;

/**
 * Смена пароля: принудительная после входа с временным паролем или добровольная из меню.
 * После успешной смены backend отзывает все refresh-сессии, приложение просит войти заново.
 */
public final class ChangePasswordActivity extends AppCompatActivity {

    public static final String EXTRA_FORCED = "forced";

    private SessionManager session;
    private OfficeSuppliesApi api;
    private boolean forced;
    private EditText etCurrent;
    private EditText etNew;
    private EditText etRepeat;
    private TextView tvError;
    private MaterialButton btnChange;
    private CircularProgressIndicator progress;
    private boolean busy;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_change_password);

        session = SessionManager.getInstance(getApplicationContext());
        api = ApiClient.api();
        forced = getIntent().getBooleanExtra(EXTRA_FORCED, false);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle(R.string.change_password_title);
        if (!forced) {
            toolbar.setNavigationIcon(android.R.drawable.ic_menu_close_clear_cancel);
            toolbar.setNavigationOnClickListener(view -> finish());
        }

        TextView tvInfo = findViewById(R.id.tvChangeInfo);
        tvInfo.setText(forced ? R.string.change_password_forced : R.string.change_password_voluntary);

        etCurrent = findViewById(R.id.etCurrentPassword);
        etNew = findViewById(R.id.etNewPassword);
        etRepeat = findViewById(R.id.etRepeatPassword);
        tvError = findViewById(R.id.tvChangeError);
        btnChange = findViewById(R.id.btnChangePassword);
        progress = findViewById(R.id.progressChange);
        MaterialButton btnLogout = findViewById(R.id.btnChangeLogout);

        btnChange.setOnClickListener(view -> submit());
        btnLogout.setOnClickListener(view -> {
            session.clear();
            Intent intent = new Intent(this, LoginActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });
    }

    @Override
    public void onBackPressed() {
        if (forced) {
            // Пока пароль не сменён, вернуться в основное меню нельзя.
            return;
        }
        super.onBackPressed();
    }

    private void submit() {
        if (busy) {
            return;
        }
        hideError();
        String current = etCurrent.getText() == null ? "" : etCurrent.getText().toString();
        String next = etNew.getText() == null ? "" : etNew.getText().toString();
        String repeat = etRepeat.getText() == null ? "" : etRepeat.getText().toString();

        if (current.isEmpty()) {
            showError("Введите текущий (временный) пароль.");
            return;
        }
        String policyError = ValidationUtils.validatePassword(next);
        if (policyError != null) {
            showError(policyError);
            return;
        }
        if (!next.equals(repeat)) {
            showError("Пароли не совпадают.");
            return;
        }
        if (next.equals(current)) {
            showError("Новый пароль должен отличаться от текущего.");
            return;
        }

        setBusy(true);
        ApiRunner.call(api.changePassword(new ApiModels.ChangePasswordRequest(current, next)),
                new ApiRunner.Callback<>() {
                    @Override
                    public void onSuccess(ApiModels.UserResponse data) {
                        setBusy(false);
                        session.clear();
                        Intent intent = new Intent(ChangePasswordActivity.this, LoginActivity.class);
                        intent.putExtra(LoginActivity.EXTRA_INFO,
                                "Пароль изменён. Войдите с новым паролем.");
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(intent);
                        finish();
                    }

                    @Override
                    public void onError(String message, int code) {
                        setBusy(false);
                        showError(message);
                    }
                });
    }

    private void setBusy(boolean value) {
        busy = value;
        etCurrent.setEnabled(!value);
        etNew.setEnabled(!value);
        etRepeat.setEnabled(!value);
        btnChange.setEnabled(!value);
        progress.setVisibility(value ? View.VISIBLE : View.GONE);
    }

    private void showError(String message) {
        tvError.setText(message);
        tvError.setVisibility(View.VISIBLE);
        UiUtils.toast(this, message);
    }

    private void hideError() {
        tvError.setVisibility(View.GONE);
    }
}
