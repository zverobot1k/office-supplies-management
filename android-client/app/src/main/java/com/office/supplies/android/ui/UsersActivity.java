package com.office.supplies.android.ui;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.office.supplies.android.R;
import com.office.supplies.android.model.ApiModels;
import com.office.supplies.android.net.ApiRunner;
import com.office.supplies.android.ui.adapter.UserAdapter;
import com.office.supplies.android.util.UiUtils;
import com.office.supplies.android.util.ValidationUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Администрирование пользователей (только ADMIN): создание, смена роли,
 * включение/отключение и сброс пароля на временный.
 */
public final class UsersActivity extends BaseActivity implements UserAdapter.Listener {

    private static final String[] ROLES = {"VIEWER", "EDITOR", "ADMIN"};

    private EditText etSearch;
    private RecyclerView recyclerView;
    private SwipeRefreshLayout swipe;
    private TextView tvEmpty;
    private UserAdapter adapter;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private int generation = 0;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!ensureAdmin()) {
            return;
        }
        setContentView(R.layout.activity_users);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationIcon(android.R.drawable.ic_menu_revert);
        toolbar.setNavigationOnClickListener(view -> finish());
        toolbar.inflateMenu(R.menu.menu_users);
        toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_create_user) {
                showCreateDialog();
                return true;
            }
            return false;
        });

        etSearch = findViewById(R.id.etUserSearch);
        recyclerView = findViewById(R.id.rvUsers);
        swipe = findViewById(R.id.swipeUsers);
        tvEmpty = findViewById(R.id.tvUsersEmpty);

        adapter = new UserAdapter(this);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(adapter);

        swipe.setOnRefreshListener(this::reload);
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
        reload();
    }

    private final Runnable searchRunnable = this::reload;

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private void reload() {
        generation++;
        int currentGeneration = generation;
        String query = ValidationUtils.trim(etSearch.getText() == null
                ? null : etSearch.getText().toString());
        ApiRunner.task(() -> ApiRunner.execute(api.users(query.isEmpty() ? null : query)),
                new ApiRunner.Callback<>() {
                    @Override
                    public void onSuccess(List<ApiModels.UserResponse> data) {
                        if (currentGeneration != generation) {
                            return;
                        }
                        swipe.setRefreshing(false);
                        adapter.setItems(data);
                        tvEmpty.setVisibility(data == null || data.isEmpty()
                                ? View.VISIBLE : View.GONE);
                    }

                    @Override
                    public void onError(String message, int code) {
                        if (currentGeneration != generation) {
                            return;
                        }
                        swipe.setRefreshing(false);
                        if (code != 401 && code != 403) {
                            showError(message);
                        }
                    }
                });
    }

    @Override
    public void onEnabledChanged(ApiModels.UserResponse user, boolean enabled) {
        ApiRunner.task(() -> ApiRunner.execute(api.setUserEnabled(user.id,
                        new ApiModels.EnabledRequest(enabled))),
                new ApiRunner.Callback<>() {
                    @Override
                    public void onSuccess(ApiModels.UserResponse data) {
                        reload();
                    }

                    @Override
                    public void onError(String message, int code) {
                        if (code != 401 && code != 403) {
                            showError(message);
                        }
                        reload();
                    }
                });
    }

    @Override
    public void onRoleClick(ApiModels.UserResponse user) {
        View view = getLayoutInflater().inflate(R.layout.dialog_user_role, null);
        Spinner spRole = view.findViewById(R.id.spEditRole);
        CheckBox cbEnabled = view.findViewById(R.id.cbEditEnabled);
        spRole.setAdapter(roleAdapter());
        for (int i = 0; i < ROLES.length; i++) {
            if (ROLES[i].equals(user.role)) {
                spRole.setSelection(i);
                break;
            }
        }
        cbEnabled.setChecked(user.enabled);

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle("Пользователь " + user.username)
                .setView(view)
                .setNegativeButton(R.string.dialog_cancel, null)
                .setPositiveButton(R.string.dialog_save, null)
                .create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String role = ROLES[spRole.getSelectedItemPosition()];
            boolean enabled = cbEnabled.isChecked();
            dialog.dismiss();
            ApiRunner.task(() -> ApiRunner.execute(api.updateUser(user.id,
                            new ApiModels.UserUpdateRequest(role, enabled))),
                    new ApiRunner.Callback<>() {
                        @Override
                        public void onSuccess(ApiModels.UserResponse data) {
                            UiUtils.toast(UsersActivity.this, "Пользователь обновлён.");
                            reload();
                        }

                        @Override
                        public void onError(String message, int code) {
                            if (code != 401 && code != 403) {
                                showError(message);
                            }
                        }
                    });
        });
    }

    @Override
    public void onResetClick(ApiModels.UserResponse user) {
        UiUtils.confirm(this, "Сбросить пароль?",
                "Пароль пользователя " + user.username
                        + " будет заменён временным, все его сессии будут завершены.",
                () -> ApiRunner.task(() -> ApiRunner.execute(api.resetPassword(user.id)),
                        new ApiRunner.Callback<>() {
                            @Override
                            public void onSuccess(ApiModels.ResetPasswordResponse data) {
                                new MaterialAlertDialogBuilder(UsersActivity.this)
                                        .setTitle("Временный пароль")
                                        .setMessage("Пользователь: " + user.username
                                                + "\nВременный пароль: " + data.temporaryPassword
                                                + "\n\nПри следующем входе потребуется сменить пароль. "
                                                + "Пароль показывается один раз.")
                                        .setPositiveButton(R.string.dialog_ok, null)
                                        .show();
                                reload();
                            }

                            @Override
                            public void onError(String message, int code) {
                                if (code != 401 && code != 403) {
                                    showError(message);
                                }
                            }
                        }));
    }

    private void showCreateDialog() {
        View view = getLayoutInflater().inflate(R.layout.dialog_user_create, null);
        EditText etUsername = view.findViewById(R.id.etNewUsername);
        EditText etPassword = view.findViewById(R.id.etNewPassword);
        Spinner spRole = view.findViewById(R.id.spNewRole);
        spRole.setAdapter(roleAdapter());
        spRole.setSelection(1);

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.menu_create_user)
                .setView(view)
                .setNegativeButton(R.string.dialog_cancel, null)
                .setPositiveButton(R.string.user_create_button, null)
                .create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String username = ValidationUtils.trim(etUsername.getText().toString());
            String password = etPassword.getText().toString();
            String usernameError = ValidationUtils.validateRequired(username, "Логин", 3, 80);
            if (usernameError != null) {
                showError(usernameError);
                return;
            }
            String passwordError = ValidationUtils.validatePassword(password);
            if (passwordError != null) {
                showError(passwordError);
                return;
            }
            String role = ROLES[spRole.getSelectedItemPosition()];
            dialog.dismiss();
            ApiRunner.task(() -> ApiRunner.execute(api.createAccount(
                            new ApiModels.CreateAccountRequest(username, password, role))),
                    new ApiRunner.Callback<>() {
                        @Override
                        public void onSuccess(ApiModels.UserResponse data) {
                            UiUtils.toast(UsersActivity.this,
                                    "Пользователь создан. При первом входе потребуется смена пароля.");
                            reload();
                        }

                        @Override
                        public void onError(String message, int code) {
                            if (code != 401 && code != 403) {
                                showError(message);
                            }
                        }
                    });
        });
    }

    private ArrayAdapter<String> roleAdapter() {
        List<String> labels = new ArrayList<>();
        for (String role : ROLES) {
            labels.add(ValidationUtils.roleName(role));
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, labels);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        return adapter;
    }
}
