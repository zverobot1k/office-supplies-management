package com.office.supplies.model;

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
