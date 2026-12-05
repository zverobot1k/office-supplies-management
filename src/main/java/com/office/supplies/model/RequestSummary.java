package com.office.supplies.model;

/* REST flow: Компактная доменная модель строки списка заявок: репозиторий возвращает её сервису, ApiMapper превращает в RequestSummaryResponse. */

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Компактное представление заявки для таблиц, поиска и Excel-экспорта.
 */
public record RequestSummary(
        long id,
        long employeeId,
        String employeeName,
        String employeeDepartment,
        LocalDate requestDate,
        RequestStatus status,
        int itemCount,
        BigDecimal total,
        String comment
) {
}
