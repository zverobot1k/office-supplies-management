package com.office.supplies.model;

import java.math.BigDecimal;

public record SupplyItemInput(
        String name,
        String category,
        int quantity,
        String unit,
        BigDecimal unitPrice
) {
}
