package com.office.supplies.controller;

/* REST flow: Общий фасад запросов статистики: REST-контроллер передаёт ему параметры, он делегирует StatisticsService. */

import com.office.supplies.model.stats.CategoryStat;
import com.office.supplies.model.stats.EmployeeStat;
import com.office.supplies.model.stats.MonthlyStat;
import com.office.supplies.model.stats.OverallStats;
import com.office.supplies.model.stats.StatusStat;
import com.office.supplies.service.StatisticsService;

import java.util.List;

public final class StatisticsController {

    private final StatisticsService statisticsService;

    public StatisticsController(StatisticsService statisticsService) {
        this.statisticsService = statisticsService;
    }

    public OverallStats overall() {
        return statisticsService.overall();
    }

    public List<StatusStat> byStatus() {
        return statisticsService.byStatus();
    }

    public List<CategoryStat> topCategories(int limit) {
        return statisticsService.topCategories(limit);
    }

    public List<EmployeeStat> topEmployees(int limit) {
        return statisticsService.topEmployees(limit);
    }

    public List<MonthlyStat> monthly(int months) {
        return statisticsService.monthly(months);
    }
}
