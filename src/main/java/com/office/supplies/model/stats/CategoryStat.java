package com.office.supplies.model.stats;

import java.math.BigDecimal;

public record CategoryStat(
        String category,
        long itemLineCount,
        long totalQuantity,
        BigDecimal totalAmount
) {
}
