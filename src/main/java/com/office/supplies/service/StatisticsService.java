package com.office.supplies.service;

/* REST flow: Сервис статистики: получает агрегаты через StatisticsRepository и формирует результаты для контроллера. */

import com.office.supplies.exception.ValidationException;
import com.office.supplies.model.RequestStatus;
import com.office.supplies.model.stats.CategoryStat;
import com.office.supplies.model.stats.EmployeeStat;
import com.office.supplies.model.stats.MonthlyStat;
import com.office.supplies.model.stats.OverallStats;
import com.office.supplies.model.stats.StatusStat;
import com.office.supplies.repository.StatisticsRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class StatisticsService {

    private final StatisticsRepository statisticsRepository;
    private final Clock clock;

    public StatisticsService(StatisticsRepository statisticsRepository) {
        this(statisticsRepository, Clock.systemDefaultZone());
    }

    public StatisticsService(StatisticsRepository statisticsRepository, Clock clock) {
        this.statisticsRepository = statisticsRepository;
        this.clock = clock;
    }

    public OverallStats overall() {
        return statisticsRepository.overall();
    }

    public List<StatusStat> byStatus() {
        Map<RequestStatus, StatusStat> statsByStatus = new EnumMap<>(RequestStatus.class);
        for (StatusStat stat : statisticsRepository.byStatus()) {
            statsByStatus.put(stat.status(), stat);
        }
        List<StatusStat> result = new ArrayList<>();
        for (RequestStatus status : RequestStatus.values()) {
            result.add(statsByStatus.getOrDefault(status,
                    new StatusStat(status, 0, BigDecimal.ZERO.setScale(2))));
        }
        return result;
    }

    public List<CategoryStat> topCategories(int limit) {
        validateLimit(limit);
        return statisticsRepository.topCategories(limit);
    }

    public List<EmployeeStat> topEmployees(int limit) {
        validateLimit(limit);
        return statisticsRepository.topEmployees(limit);
    }

    /**
     * Возвращает статистику за последние {@code months} месяцев, включая месяцы без заявок.
     */
    public List<MonthlyStat> monthly(int months) {
        if (months < 1 || months > 60) {
            throw new ValidationException("Количество месяцев должно быть от 1 до 60.");
        }
        YearMonth currentMonth = YearMonth.now(clock);
        YearMonth fromMonth = currentMonth.minusMonths(months - 1L);
        Map<YearMonth, MonthlyStat> statsByMonth = new HashMap<>();
        for (MonthlyStat stat : statisticsRepository.monthly(fromMonth)) {
            statsByMonth.put(stat.month(), stat);
        }
        List<MonthlyStat> result = new ArrayList<>();
        for (YearMonth month = fromMonth; !month.isAfter(currentMonth); month = month.plusMonths(1)) {
            result.add(statsByMonth.getOrDefault(month,
                    new MonthlyStat(month, 0, BigDecimal.ZERO.setScale(2))));
        }
        return result;
    }

    private static void validateLimit(int limit) {
        if (limit < 1 || limit > 50) {
            throw new ValidationException("Количество строк статистики должно быть от 1 до 50.");
        }
    }
}
