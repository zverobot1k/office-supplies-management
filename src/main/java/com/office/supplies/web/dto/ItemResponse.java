package com.office.supplies.web.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ItemResponse(
        long id,
        long requestId,
        String name,
        String category,
        int quantity,
        String unit,
        BigDecimal unitPrice,
        BigDecimal lineTotal,
        LocalDateTime createdAt
) {
}
