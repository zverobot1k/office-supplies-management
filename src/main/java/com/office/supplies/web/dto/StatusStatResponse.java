package com.office.supplies.web.dto;

/* REST flow: Выходной REST DTO: ApiMapper формирует его после бизнес-слоя, Jackson сериализует в JSON-ответ. */

import com.office.supplies.model.RequestStatus;

import java.math.BigDecimal;

public record StatusStatResponse(
        RequestStatus status,
        String statusName,
        long requestCount,
        BigDecimal totalAmount
) {
}
