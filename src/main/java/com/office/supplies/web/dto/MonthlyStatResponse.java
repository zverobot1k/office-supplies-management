package com.office.supplies.web.dto;

import java.math.BigDecimal;

public record MonthlyStatResponse(
        String month,
        long requestCount,
        BigDecimal totalAmount
) {
}
