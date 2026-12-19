package com.office.supplies.android.ui;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.office.supplies.android.R;
import com.office.supplies.android.model.ApiModels;
import com.office.supplies.android.net.ApiClient;
import com.office.supplies.android.net.ApiRunner;
import com.office.supplies.android.security.SessionManager;
import com.office.supplies.android.util.ValidationUtils;

/**
 * Экран входа. При запуске молча обновляет сохранённую сессию по refresh-токену,
 * иначе показывает форму. Access JWT живёт только в памяти.
 */
public final class LoginActivity extends BaseActivity {

    public static final String EXTRA_SESSION_EXPIRED = "session_expired";
    public static final String EXTRA_INFO = "info";

    private EditText etUsername;
    private EditText etPassword;
    private TextView tvError;
    private TextView tvInfo;
    private MaterialButton btnLogin;
    private CircularProgressIndicator progress;
    private boolean busy;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        etUsername = findViewById(R.id.etUsername);
        etPassword = findViewById(R.id.etPassword);
        tvError = findViewById(R.id.tvLoginError);
        tvInfo = findViewById(R.id.tvLoginInfo);
        btnLogin = findViewById(R.id.btnLogin);
        progress = findViewById(R.id.progressLogin);

        btnLogin.setOnClickListener(view -> submit());
        etPassword.setOnEditorActionListener((view, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submit();
                return true;
            }
            return false;
        });

        String info = getIntent().getStringExtra(EXTRA_INFO);
        if (info != null && !info.isBlank()) {
            showInfo(info);
        } else if (getIntent().getBooleanExtra(EXTRA_SESSION_EXPIRED, false)) {
            showInfo(getString(R.string.session_expired));
        }

        if (session.hasRefreshToken() && savedInstanceState == null) {
            silentRefresh();
        }
    }

    private void silentRefresh() {
        setBusy(true);
        showInfo(getString(R.string.login_checking_session));
        String refreshToken = session.getRefreshToken();
        ApiRunner.call(ApiClient.refreshApi().refresh(new ApiModels.RefreshRequest(refreshToken)),
                new ApiRunner.Callback<>() {
                    @Override
                    public void onSuccess(ApiModels.TokenPair pair) {
                        try {
                            session.saveTokens(pair);
                        } catch (RuntimeException exception) {
                            session.clear();
                            setBusy(false);
                            hideInfo();
                            showError("Не удалось сохранить сессию. Войдите снова.");
                            return;
                        }
                        loadCurrentUser();
                    }

                    @Override
                    public void onError(String message, int code) {
                        session.clear();
                        setBusy(false);
                        hideInfo();
                        if (code == 401 || code == 403) {
                            showInfo(getString(R.string.session_expired));
                        } else {
                            showError(message);
                        }
                    }
                });
    }

    private void submit() {
        if (busy) {
            return;
        }
        hideKeyboard();
        hideError();
        hideInfo();

        String username = ValidationUtils.trim(etUsername.getText() == null
                ? null : etUsername.getText().toString());
        String password = etPassword.getText() == null ? "" : etPassword.getText().toString();

        if (username.isEmpty()) {
            showError("Введите логин (email).");
            etUsername.requestFocus();
            return;
        }
        if (password.isEmpty()) {
            showError("Введите пароль.");
            etPassword.requestFocus();
            return;
        }

        setBusy(true);
        api.login(new ApiModels.LoginRequest(username, password))
                .enqueue(new retrofit2.Callback<>() {
                    @Override
                    public void onResponse(retrofit2.Call<ApiModels.TokenPair> call,
                                           retrofit2.Response<ApiModels.TokenPair> response) {
                        if (!response.isSuccessful() || response.body() == null) {
                            setBusy(false);
                            showError(extractError(response));
                            return;
                        }
                        try {
                            session.saveTokens(response.body());
                        } catch (RuntimeException exception) {
                            session.clear();
                            setBusy(false);
                            showError("Не удалось сохранить сессию.");
                            return;
                        }
                        loadCurrentUser();
                    }

                    @Override
                    public void onFailure(retrofit2.Call<ApiModels.TokenPair> call, Throwable throwable) {
                        setBusy(false);
                        showError("Нет соединения с сервером. Проверьте, что backend запущен.");
                    }
                });
    }

    private void loadCurrentUser() {
        api.me().enqueue(new retrofit2.Callback<>() {
            @Override
            public void onResponse(retrofit2.Call<ApiModels.UserResponse> call,
                                   retrofit2.Response<ApiModels.UserResponse> response) {
                if (!response.isSuccessful() || response.body() == null) {
                    session.clear();
                    setBusy(false);
                    hideInfo();
                    showError(extractError(response));
                    return;
                }
                session.setCurrentUser(response.body());
                setBusy(false);
                route(response.body());
            }

            @Override
            public void onFailure(retrofit2.Call<ApiModels.UserResponse> call, Throwable throwable) {
                session.clear();
                setBusy(false);
                hideInfo();
                showError("Не удалось получить данные пользователя. Повторите вход.");
            }
        });
    }

    private void route(ApiModels.UserResponse user) {
        if (user.mustChangePassword) {
            Intent intent = new Intent(this, ChangePasswordActivity.class);
            intent.putExtra(ChangePasswordActivity.EXTRA_FORCED, true);
            startActivity(intent);
        } else {
            startActivity(new Intent(this, MainActivity.class));
        }
        finish();
    }

    private String extractError(retrofit2.Response<?> response) {
        if (response.code() == 401) {
            return "Неверный логин или пароль.";
        }
        if (response.code() == 403) {
            return "Учётная запись отключена или доступ запрещён.";
        }
        try {
            ApiModels.ProblemDetail problem = ApiClient.gson()
                    .fromJson(response.errorBody() == null ? "" : response.errorBody().string(),
                            ApiModels.ProblemDetail.class);
            if (problem != null && problem.detail != null && !problem.detail.isBlank()) {
                return problem.detail;
            }
        } catch (Exception ignored) {
            // тело ошибки не распознано — покажем общий текст
        }
        return "Ошибка входа (код " + response.code() + ").";
    }

    private void setBusy(boolean value) {
        busy = value;
        btnLogin.setEnabled(!value);
        etUsername.setEnabled(!value);
        etPassword.setEnabled(!value);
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

    private void showInfo(String message) {
        tvInfo.setText(message);
        tvInfo.setVisibility(View.VISIBLE);
    }

    private void hideInfo() {
        tvInfo.setVisibility(View.GONE);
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
}
