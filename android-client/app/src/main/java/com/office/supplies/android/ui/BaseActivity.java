package com.office.supplies.android.ui;

import android.content.Intent;
import android.os.Bundle;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.office.supplies.android.net.ApiClient;
import com.office.supplies.android.net.OfficeSuppliesApi;
import com.office.supplies.android.security.SessionManager;
import com.office.supplies.android.util.UiUtils;

/**
 * Базовый экран: доступ к сессии, API и единый переход на вход при отсутствии сессии.
 */
public abstract class BaseActivity extends AppCompatActivity {

    protected SessionManager session;
    protected OfficeSuppliesApi api;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        session = SessionManager.getInstance(getApplicationContext());
        api = ApiClient.api();
    }

    protected boolean ensureSession() {
        if (!session.hasRefreshToken()) {
            goToLogin(null);
            return false;
        }
        return true;
    }

    protected boolean ensureAdmin() {
        if (!ensureSession()) {
            return false;
        }
        if (!session.isAdmin()) {
            UiUtils.toast(this, "Раздел доступен только администратору.");
            finish();
            return false;
        }
        return true;
    }

    protected void goToLogin(@Nullable String info) {
        Intent intent = new Intent(this, LoginActivity.class);
        if (info != null) {
            intent.putExtra(LoginActivity.EXTRA_INFO, info);
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    protected void showError(String message) {
        UiUtils.toast(this, message == null || message.isBlank()
                ? "Произошла ошибка. Повторите попытку." : message);
    }
}
