package com.office.supplies.model.stats;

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
