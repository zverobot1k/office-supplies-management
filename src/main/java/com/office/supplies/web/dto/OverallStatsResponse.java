package com.office.supplies.web.dto;

/* REST flow: Выходной REST DTO: ApiMapper формирует его после бизнес-слоя, Jackson сериализует в JSON-ответ. */

import java.math.BigDecimal;

public record OverallStatsResponse(
        long employeeCount,
        long activeEmployeeCount,
        long requestCount,
        long itemCount,
        BigDecimal totalAmount,
        BigDecimal averageRequestAmount
) {
}
