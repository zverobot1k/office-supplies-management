package com.office.supplies.model.stats;

import java.math.BigDecimal;

public record EmployeeStat(
        long employeeId,
        String employeeName,
        String department,
        long requestCount,
        BigDecimal totalAmount
) {
}
