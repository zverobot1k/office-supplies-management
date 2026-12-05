package com.office.supplies.model;

/* REST flow: Доменная модель заявки: RequestService и репозиторий обмениваются ею; HibernateModelMapper создаёт её из Entity, ApiMapper — response DTO. */

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record SupplyRequest(
        long id,
        long employeeId,
        String employeeName,
        String employeeDepartment,
        LocalDate requestDate,
        RequestStatus status,
        String comment,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        List<SupplyItem> items
) {

    public SupplyRequest {
        items = List.copyOf(items);
    }

    public BigDecimal total() {
        return items.stream()
                .map(SupplyItem::lineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    public int itemCount() {
        return items.size();
    }
}
