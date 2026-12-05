package com.office.supplies.model.stats;

/* REST flow: Доменная строка статистики по категориям: репозиторий возвращает её сервису, ApiMapper формирует DTO ответа. */

import java.math.BigDecimal;

public record CategoryStat(
        String category,
        long itemLineCount,
        long totalQuantity,
        BigDecimal totalAmount
) {
}
