package com.office.supplies.android.ui;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.office.supplies.android.R;
import com.office.supplies.android.model.ApiModels;
import com.office.supplies.android.net.ApiRunner;
import com.office.supplies.android.ui.adapter.AuditAdapter;
import com.office.supplies.android.util.ValidationUtils;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Журнал аудита (только ADMIN): поиск, фильтр по действию, серверная пагинация.
 */
public final class AuditActivity extends BaseActivity {

    private static final int PAGE_SIZE = 30;
    private static final String[] ACTIONS = {null, "LOGIN", "POST", "PUT", "PATCH", "DELETE"};
    private static final String[] ACTION_LABELS = {
            "Все действия", "LOGIN (вход)", "POST (создание)", "PUT (изменение)",
            "PATCH (частичное изменение)", "DELETE (удаление)"
    };

    private EditText etSearch;
    private Spinner spAction;
    private RecyclerView recyclerView;
    private SwipeRefreshLayout swipe;
    private TextView tvEmpty;
    private LinearProgressIndicator progressPage;
    private AuditAdapter adapter;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean loading;
    private boolean hasMore = true;
    private int currentPage = 0;
    private int generation = 0;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!ensureAdmin()) {
            return;
        }
        setContentView(R.layout.activity_audit);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationIcon(android.R.drawable.ic_menu_revert);
        toolbar.setNavigationOnClickListener(view -> finish());

        etSearch = findViewById(R.id.etAuditSearch);
        spAction = findViewById(R.id.spAuditAction);
        recyclerView = findViewById(R.id.rvAudit);
        swipe = findViewById(R.id.swipeAudit);
        tvEmpty = findViewById(R.id.tvAuditEmpty);
        progressPage = findViewById(R.id.progressAuditPage);

        adapter = new AuditAdapter();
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

        ArrayAdapter<String> actionAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, ACTION_LABELS);
        actionAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spAction.setAdapter(actionAdapter);
        spAction.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                reload();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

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
        if (adapter == null) {
            return;
        }
        generation++;
        loading = false;
        hasMore = true;
        currentPage = 0;
        loadPage(0, true, generation);
    }

    private void loadPage(int page, boolean reset, int requestGeneration) {
        if (loading && !reset) {
            return;
        }
        loading = true;
        progressPage.setVisibility(View.VISIBLE);
        Map<String, String> query = new LinkedHashMap<>();
        String text = ValidationUtils.trim(etSearch.getText() == null
                ? null : etSearch.getText().toString());
        if (!text.isEmpty()) {
            query.put("query", text);
        }
        int actionPos = spAction.getSelectedItemPosition();
        if (actionPos > 0 && actionPos < ACTIONS.length) {
            query.put("action", ACTIONS[actionPos]);
        }
        query.put("page", String.valueOf(page));
        query.put("size", String.valueOf(PAGE_SIZE));

        ApiRunner.task(() -> ApiRunner.execute(api.audit(query)),
                new ApiRunner.Callback<>() {
                    @Override
                    public void onSuccess(ApiModels.PageResponse<ApiModels.AuditEventResponse> data) {
                        if (requestGeneration != generation) {
                            return;
                        }
                        loading = false;
                        progressPage.setVisibility(View.GONE);
                        swipe.setRefreshing(false);
                        currentPage = page;
                        List<ApiModels.AuditEventResponse> content = data == null
                                || data.content == null ? List.of() : data.content;
                        if (reset) {
                            adapter.setItems(content);
                        } else {
                            adapter.appendItems(content);
                        }
                        hasMore = data != null && page + 1 < data.totalPages;
                        tvEmpty.setVisibility(adapter.getItemCount() == 0
                                ? View.VISIBLE : View.GONE);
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
}
