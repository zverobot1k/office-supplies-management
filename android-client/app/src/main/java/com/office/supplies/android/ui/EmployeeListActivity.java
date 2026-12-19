package com.office.supplies.android.ui;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.appbar.MaterialToolbar;
import com.office.supplies.android.R;
import com.office.supplies.android.model.ApiModels;
import com.office.supplies.android.net.ApiRunner;
import com.office.supplies.android.ui.adapter.EmployeeAdapter;
import com.office.supplies.android.util.ValidationUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Справочник сотрудников: поиск, обновление свайпом, администрирование
 * (создание/редактирование/активность) только для ADMIN.
 */
public final class EmployeeListActivity extends BaseActivity implements EmployeeAdapter.Listener {

    private EditText etSearch;
    private RecyclerView recyclerView;
    private SwipeRefreshLayout swipe;
    private TextView tvEmpty;
    private EmployeeAdapter adapter;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean loading;
    private boolean loadedOnce;
    private int generation = 0;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!ensureSession()) {
            return;
        }
        setContentView(R.layout.activity_employee_list);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationIcon(android.R.drawable.ic_menu_revert);
        toolbar.setNavigationOnClickListener(view -> finish());
        toolbar.inflateMenu(R.menu.menu_employees);
        toolbar.getMenu().findItem(R.id.action_create_employee)
                .setVisible(session.isAdmin());
        toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_create_employee) {
                startActivity(new Intent(this, EmployeeFormActivity.class));
                return true;
            }
            return false;
        });

        etSearch = findViewById(R.id.etEmployeeSearch);
        recyclerView = findViewById(R.id.rvEmployees);
        swipe = findViewById(R.id.swipeEmployees);
        tvEmpty = findViewById(R.id.tvEmployeesEmpty);

        adapter = new EmployeeAdapter(this, session.isAdmin());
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
    protected void onResume() {
        super.onResume();
        if (loadedOnce) {
            reload();
        } else {
            loadedOnce = true;
        }
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private void reload() {
        generation++;
        int currentGeneration = generation;
        loading = true;
        String query = ValidationUtils.trim(etSearch.getText() == null
                ? null : etSearch.getText().toString());
        Map<String, String> params = new HashMap<>();
        if (!query.isEmpty()) {
            params.put("query", query);
        }
        ApiRunner.task(() -> ApiRunner.execute(api.employees(params)),
                new ApiRunner.Callback<>() {
                    @Override
                    public void onSuccess(List<ApiModels.EmployeeResponse> data) {
                        if (currentGeneration != generation) {
                            return;
                        }
                        loading = false;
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
                        loading = false;
                        swipe.setRefreshing(false);
                        if (code != 401 && code != 403) {
                            showError(message);
                        }
                    }
                });
    }

    @Override
    public void onEmployeeClick(ApiModels.EmployeeResponse employee) {
        if (!session.isAdmin()) {
            return;
        }
        Intent intent = new Intent(this, EmployeeFormActivity.class);
        intent.putExtra(EmployeeFormActivity.EXTRA_EMPLOYEE_ID, employee.id);
        startActivity(intent);
    }

    @Override
    public void onActiveChanged(ApiModels.EmployeeResponse employee, boolean active) {
        ApiRunner.task(() -> ApiRunner.execute(api.setEmployeeActive(employee.id,
                        new ApiModels.ActiveChangeRequest(active))),
                new ApiRunner.Callback<>() {
                    @Override
                    public void onSuccess(ApiModels.EmployeeResponse data) {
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
}
