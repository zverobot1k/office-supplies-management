package com.office.supplies.model;

/* REST flow: Внутренние входные поля позиции: ApiMapper создаёт её из ItemRequest DTO, затем RequestService проверяет и строит доменную SupplyItem. */

import java.math.BigDecimal;

public record SupplyItemInput(
        String name,
        String category,
        int quantity,
        String unit,
        BigDecimal unitPrice
) {
}
