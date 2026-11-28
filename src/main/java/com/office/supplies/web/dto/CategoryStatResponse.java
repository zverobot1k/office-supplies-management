package com.office.supplies.web.dto;

import java.math.BigDecimal;

public record CategoryStatResponse(
        String category,
        long itemLineCount,
        long totalQuantity,
        BigDecimal totalAmount
) {
}
