package com.office.supplies.model;

/* REST flow: Доменная модель позиции заявки: RequestService и репозитории используют её; между ней и Hibernate Entity работает Hibernate-репозиторий. */

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

public record SupplyItem(
        long id,
        long requestId,
        String name,
        String category,
        int quantity,
        String unit,
        BigDecimal unitPrice,
        LocalDateTime createdAt
) {

    public BigDecimal lineTotal() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);
    }
}
