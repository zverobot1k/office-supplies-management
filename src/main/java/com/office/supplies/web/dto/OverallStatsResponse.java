package com.office.supplies.web.dto;

import java.math.BigDecimal;

public record OverallStatsResponse(
        long employeeCount,
        long activeEmployeeCount,
        long requestCount,
        long itemCount,
        BigDecimal totalAmount,
        BigDecimal averageRequestAmount
) {
}
