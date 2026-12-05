package com.office.supplies.web.dto;

/* REST flow: Выходной REST DTO: ApiMapper формирует его после бизнес-слоя, Jackson сериализует в JSON-ответ. */

import com.office.supplies.model.RequestStatus;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Компактное представление заявки для списков и таблиц.
 */
public record RequestSummaryResponse(
        long id,
        long employeeId,
        String employeeName,
        String employeeDepartment,
        LocalDate requestDate,
        RequestStatus status,
        String statusName,
        int itemCount,
        BigDecimal total,
        String comment
) {
}
