package com.office.supplies.web.dto;

/* REST flow: Выходной REST DTO: ApiMapper формирует его после бизнес-слоя, Jackson сериализует в JSON-ответ. */

import java.math.BigDecimal;

public record CategoryStatResponse(
        String category,
        long itemLineCount,
        long totalQuantity,
        BigDecimal totalAmount
) {
}
