package com.office.supplies.web.dto;

import com.office.supplies.model.RequestStatus;

import java.math.BigDecimal;

public record StatusStatResponse(
        RequestStatus status,
        String statusName,
        long requestCount,
        BigDecimal totalAmount
) {
}
