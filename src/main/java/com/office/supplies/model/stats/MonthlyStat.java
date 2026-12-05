package com.office.supplies.model.stats;

/* REST flow: Доменная строка помесячной статистики: репозиторий возвращает её сервису, ApiMapper формирует DTO ответа. */

import java.math.BigDecimal;
import java.time.YearMonth;

public record MonthlyStat(
        YearMonth month,
        long requestCount,
        BigDecimal totalAmount
) {
}
