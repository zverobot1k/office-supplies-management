package com.office.supplies.model.stats;

/* REST flow: Доменная строка статистики по статусам: репозиторий возвращает её сервису, ApiMapper формирует DTO ответа. */

import com.office.supplies.model.RequestStatus;

import java.math.BigDecimal;

public record StatusStat(
        RequestStatus status,
        long requestCount,
        BigDecimal totalAmount
) {
}
