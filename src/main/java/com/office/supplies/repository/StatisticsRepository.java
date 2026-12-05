package com.office.supplies.repository;

/* REST flow: Контракт чтения агрегированной статистики; REST-конфигурация связывает его с HibernateStatisticsRepository. */

import com.office.supplies.model.stats.CategoryStat;
import com.office.supplies.model.stats.EmployeeStat;
import com.office.supplies.model.stats.MonthlyStat;
import com.office.supplies.model.stats.OverallStats;
import com.office.supplies.model.stats.StatusStat;

import java.time.YearMonth;
import java.util.List;

public interface StatisticsRepository {

    OverallStats overall();

    List<StatusStat> byStatus();

    List<CategoryStat> topCategories(int limit);

    List<EmployeeStat> topEmployees(int limit);

    List<MonthlyStat> monthly(YearMonth fromMonth);
}
