package com.office.supplies.model;

import java.time.LocalDate;
import java.util.List;

public record RequestInput(
        long employeeId,
        LocalDate requestDate,
        String comment,
        List<SupplyItemInput> items
) {

    public RequestInput {
        items = List.copyOf(items);
    }
}
