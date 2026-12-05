package com.office.supplies.web.dto;

/* REST flow: Выходной REST DTO: ApiMapper формирует его после бизнес-слоя, Jackson сериализует в JSON-ответ. */

import com.office.supplies.model.RequestStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Полное представление заявки с позициями и подсказками для UI:
 * какие переходы доступны, можно ли редактировать и удалять.
 */
public record RequestResponse(
        long id,
        long employeeId,
        String employeeName,
        String employeeDepartment,
        LocalDate requestDate,
        RequestStatus status,
        String statusName,
        String comment,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        BigDecimal total,
        int itemCount,
        boolean editable,
        boolean deletable,
        List<RequestStatus> allowedTransitions,
        List<ItemResponse> items
) {
}
