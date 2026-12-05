package com.office.supplies.model.stats;

/* REST flow: Доменная строка статистики по сотрудникам: репозиторий возвращает её сервису, ApiMapper формирует DTO ответа. */

import java.math.BigDecimal;

public record EmployeeStat(
        long employeeId,
        String employeeName,
        String department,
        long requestCount,
        BigDecimal totalAmount
) {
}
