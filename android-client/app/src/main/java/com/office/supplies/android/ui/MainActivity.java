package com.office.supplies.android.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.google.android.material.button.MaterialButton;
import com.office.supplies.android.R;
import com.office.supplies.android.model.ApiModels;
import com.office.supplies.android.net.ApiRunner;
import com.office.supplies.android.util.UiUtils;
import com.office.supplies.android.util.ValidationUtils;

/**
 * Главное меню: текущий пользователь, аналитика, заявки, справочник сотрудников,
 * разделы администратора (пользователи и аудит), смена пароля и выход.
 */
public final class MainActivity extends BaseActivity {

    private TextView tvUsername;
    private TextView tvRole;
    private TextView tvNotice;
    private MaterialButton btnUsers;
    private MaterialButton btnAudit;
    private boolean loggingOut;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!ensureSession()) {
            return;
        }
        if (session.getCurrentUser() != null && session.getCurrentUser().mustChangePassword) {
            Intent intent = new Intent(this, ChangePasswordActivity.class);
            intent.putExtra(ChangePasswordActivity.EXTRA_FORCED, true);
            startActivity(intent);
            finish();
            return;
        }
        setContentView(R.layout.activity_main);

        tvUsername = findViewById(R.id.tvMainUsername);
        tvRole = findViewById(R.id.tvMainRole);
        tvNotice = findViewById(R.id.tvMainNotice);
        btnUsers = findViewById(R.id.btnUsers);
        btnAudit = findViewById(R.id.btnAudit);

        findViewById(R.id.btnAnalytics).setOnClickListener(view ->
                startActivity(new Intent(this, AnalyticsActivity.class)));
        findViewById(R.id.btnRequests).setOnClickListener(view ->
                startActivity(new Intent(this, RequestListActivity.class)));
        findViewById(R.id.btnEmployees).setOnClickListener(view ->
                startActivity(new Intent(this, EmployeeListActivity.class)));
        btnUsers.setOnClickListener(view ->
                startActivity(new Intent(this, UsersActivity.class)));
        btnAudit.setOnClickListener(view ->
                startActivity(new Intent(this, AuditActivity.class)));
        findViewById(R.id.btnMainChangePassword).setOnClickListener(view -> {
            Intent intent = new Intent(this, ChangePasswordActivity.class);
            intent.putExtra(ChangePasswordActivity.EXTRA_FORCED, false);
            startActivity(intent);
        });
        findViewById(R.id.btnMainLogout).setOnClickListener(view -> logout());

        bindUser(session.getCurrentUser());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (session != null && session.hasRefreshToken()) {
            refreshMe();
        }
    }

    private void refreshMe() {
        ApiRunner.call(api.me(), new ApiRunner.Callback<>() {
            @Override
            public void onSuccess(ApiModels.UserResponse user) {
                session.setCurrentUser(user);
                bindUser(user);
                if (user.mustChangePassword) {
                    Intent intent = new Intent(MainActivity.this, ChangePasswordActivity.class);
                    intent.putExtra(ChangePasswordActivity.EXTRA_FORCED, true);
                    startActivity(intent);
                    finish();
                }
            }

            @Override
            public void onError(String message, int code) {
                if (code == 401 || code == 403) {
                    goToLogin(getString(R.string.session_expired));
                }
            }
        });
    }

    private void bindUser(@Nullable ApiModels.UserResponse user) {
        if (user == null) {
            tvUsername.setText("—");
            tvRole.setText("—");
            return;
        }
        tvUsername.setText(user.username);
        tvRole.setText(ValidationUtils.roleName(user.role));

        boolean admin = "ADMIN".equals(user.role);
        btnUsers.setVisibility(admin ? View.VISIBLE : View.GONE);
        btnAudit.setVisibility(admin ? View.VISIBLE : View.GONE);

        StringBuilder notice = new StringBuilder();
        if (user.mustChangePassword) {
            notice.append("Требуется сменить временный пароль.");
        }
        if (!user.enabled) {
            if (notice.length() > 0) {
                notice.append(' ');
            }
            notice.append("Учётная запись отключена.");
        }
        tvNotice.setText(notice.toString());
        tvNotice.setVisibility(notice.length() > 0 ? View.VISIBLE : View.GONE);
    }

    private void logout() {
        if (loggingOut) {
            return;
        }
        loggingOut = true;
        String refreshToken = session.getRefreshToken();
        if (refreshToken == null || refreshToken.isBlank()) {
            session.clear();
            goToLogin(null);
            return;
        }
        // Выход не должен блокировать UI: даже при ошибке сети локальная сессия очищается.
        ApiRunner.task(() -> {
            try {
                ApiRunner.execute(api.logout(new ApiModels.RefreshRequest(refreshToken)));
            } catch (Exception ignored) {
                // сессия всё равно удаляется локально
            }
            return Boolean.TRUE;
        }, new ApiRunner.Callback<>() {
            @Override
            public void onSuccess(Boolean ignored) {
                finishLogout();
            }

            @Override
            public void onError(String message, int code) {
                finishLogout();
            }
        });
    }

    private void finishLogout() {
        session.clear();
        goToLogin(null);
    }
}
