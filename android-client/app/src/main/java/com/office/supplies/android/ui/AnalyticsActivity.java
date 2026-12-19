package com.office.supplies.android.ui;

import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.office.supplies.android.R;
import com.office.supplies.android.model.ApiModels;
import com.office.supplies.android.net.ApiRunner;
import com.office.supplies.android.util.FormatUtils;
import com.office.supplies.android.util.ValidationUtils;

import java.util.List;

/**
 * Аналитическая панель: общая сводка, группировка по статусам, сотрудникам
 * (справочнику) и диапазонам итоговой суммы (вычисляемому показателю).
 */
public final class AnalyticsActivity extends BaseActivity {

    private SwipeRefreshLayout swipe;
    private CircularProgressIndicator progress;
    private TextView tvTotal;
    private TextView tvActive;
    private TextView tvArchived;
    private TextView tvWithComment;
    private TextView tvAverage;
    private TextView tvTotalAmount;
    private LinearLayout llStatus;
    private LinearLayout llEmployees;
    private LinearLayout llBuckets;
    private boolean loading;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!ensureSession()) {
            return;
        }
        setContentView(R.layout.activity_analytics);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationIcon(android.R.drawable.ic_menu_revert);
        toolbar.setNavigationOnClickListener(view -> finish());

        swipe = findViewById(R.id.swipeAnalytics);
        progress = findViewById(R.id.progressAnalytics);
        tvTotal = findViewById(R.id.tvStatsTotal);
        tvActive = findViewById(R.id.tvStatsActive);
        tvArchived = findViewById(R.id.tvStatsArchived);
        tvWithComment = findViewById(R.id.tvStatsWithComment);
        tvAverage = findViewById(R.id.tvStatsAverage);
        tvTotalAmount = findViewById(R.id.tvStatsTotalAmount);
        llStatus = findViewById(R.id.llStatusStats);
        llEmployees = findViewById(R.id.llEmployeeStats);
        llBuckets = findViewById(R.id.llTotalBuckets);

        swipe.setOnRefreshListener(this::load);
        load();
    }

    private void load() {
        if (loading) {
            return;
        }
        loading = true;
        progress.setVisibility(View.VISIBLE);
        ApiRunner.task(() -> new AnalyticsData(
                ApiRunner.execute(api.statsOverview()),
                ApiRunner.execute(api.statusStats()),
                ApiRunner.execute(api.topEmployees(10)),
                ApiRunner.execute(api.totalBuckets())
        ), new ApiRunner.Callback<>() {
            @Override
            public void onSuccess(AnalyticsData data) {
                loading = false;
                progress.setVisibility(View.GONE);
                swipe.setRefreshing(false);
                bind(data);
            }

            @Override
            public void onError(String message, int code) {
                loading = false;
                progress.setVisibility(View.GONE);
                swipe.setRefreshing(false);
                showError(message);
            }
        });
    }

    private void bind(AnalyticsData data) {
        ApiModels.StatsOverview overview = data.overview;
        if (overview != null) {
            tvTotal.setText(String.valueOf(overview.totalRequests));
            tvActive.setText(String.valueOf(overview.activeRequests));
            tvArchived.setText(String.valueOf(overview.archivedRequests));
            tvWithComment.setText(String.valueOf(overview.withCommentRequests));
            tvAverage.setText(FormatUtils.money(overview.averageTotal));
            tvTotalAmount.setText(FormatUtils.money(overview.totalAmount));
        }

        llStatus.removeAllViews();
        if (data.statuses == null || data.statuses.isEmpty()) {
            addLine(llStatus, "Нет данных", "");
        } else {
            for (ApiModels.StatusStatResponse stat : data.statuses) {
                String name = stat.statusName != null && !stat.statusName.isBlank()
                        ? stat.statusName : ValidationUtils.displayStatus(stat.status);
                addLine(llStatus, name, stat.requestCount + " заявок • "
                        + FormatUtils.money(stat.totalAmount));
            }
        }

        llEmployees.removeAllViews();
        if (data.employees == null || data.employees.isEmpty()) {
            addLine(llEmployees, "Нет данных", "");
        } else {
            for (ApiModels.EmployeeStatResponse stat : data.employees) {
                String title = FormatUtils.text(stat.employeeName)
                        + (stat.department == null || stat.department.isBlank()
                        ? "" : " (" + stat.department + ")");
                addLine(llEmployees, title, stat.requestCount + " заявок • "
                        + FormatUtils.money(stat.totalAmount));
            }
        }

        llBuckets.removeAllViews();
        if (data.buckets == null || data.buckets.isEmpty()) {
            addLine(llBuckets, "Нет данных", "");
        } else {
            for (ApiModels.TotalBucket bucket : data.buckets) {
                addLine(llBuckets, FormatUtils.text(bucket.label), bucket.requestCount + " заявок • "
                        + FormatUtils.money(bucket.totalAmount));
            }
        }
    }

    private void addLine(LinearLayout parent, String label, String value) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(5), 0, dp(5));

        TextView tvLabel = new TextView(this);
        tvLabel.setText(label);
        tvLabel.setTextSize(14f);
        tvLabel.setTextColor(getColor(R.color.textPrimary));
        tvLabel.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(tvLabel);

        TextView tvValue = new TextView(this);
        tvValue.setText(value);
        tvValue.setTextSize(13f);
        tvValue.setTypeface(Typeface.DEFAULT_BOLD);
        tvValue.setTextColor(getColor(R.color.primary));
        tvValue.setGravity(android.view.Gravity.END);
        row.addView(tvValue);

        parent.addView(row);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static final class AnalyticsData {
        final ApiModels.StatsOverview overview;
        final List<ApiModels.StatusStatResponse> statuses;
        final List<ApiModels.EmployeeStatResponse> employees;
        final List<ApiModels.TotalBucket> buckets;

        AnalyticsData(ApiModels.StatsOverview overview,
                      List<ApiModels.StatusStatResponse> statuses,
                      List<ApiModels.EmployeeStatResponse> employees,
                      List<ApiModels.TotalBucket> buckets) {
            this.overview = overview;
            this.statuses = statuses;
            this.employees = employees;
            this.buckets = buckets;
        }
    }
}
