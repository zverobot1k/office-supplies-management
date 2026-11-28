package com.office.supplies.web.dto;

import java.math.BigDecimal;

public record EmployeeStatResponse(
        long employeeId,
        String employeeName,
        String department,
        long requestCount,
        BigDecimal totalAmount
) {
}
