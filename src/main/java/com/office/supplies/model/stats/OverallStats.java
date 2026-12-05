package com.office.supplies.model.stats;

/* REST flow: Доменный результат общей статистики: StatisticsService получает его от репозитория, ApiMapper формирует REST DTO. */

import java.math.BigDecimal;

public record OverallStats(
        long employeeCount,
        long activeEmployeeCount,
        long requestCount,
        long itemCount,
        BigDecimal totalAmount,
        BigDecimal averageRequestAmount
) {
}
