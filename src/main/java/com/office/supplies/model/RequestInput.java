package com.office.supplies.model;

/* REST flow: Внутренняя команда создания заявки: ApiMapper создаёт её из REST DTO, затем RequestController передаёт RequestService. */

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
