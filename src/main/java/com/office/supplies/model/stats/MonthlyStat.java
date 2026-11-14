package com.office.supplies.model.stats;

import java.math.BigDecimal;
import java.time.YearMonth;

public record MonthlyStat(
        YearMonth month,
        long requestCount,
        BigDecimal totalAmount
) {
}
