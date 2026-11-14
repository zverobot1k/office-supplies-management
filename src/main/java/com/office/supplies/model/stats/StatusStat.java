package com.office.supplies.model.stats;

import com.office.supplies.model.RequestStatus;

import java.math.BigDecimal;

public record StatusStat(
        RequestStatus status,
        long requestCount,
        BigDecimal totalAmount
) {
}
