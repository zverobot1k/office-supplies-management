package com.office.supplies.web.dto;

/* REST flow: Выходной REST DTO: ApiMapper формирует его после бизнес-слоя, Jackson сериализует в JSON-ответ. */

import java.math.BigDecimal;

public record EmployeeStatResponse(
        long employeeId,
        String employeeName,
        String department,
        long requestCount,
        BigDecimal totalAmount
) {
}
