package com.office.supplies.web.dto;

/* REST flow: Выходной REST DTO: ApiMapper формирует его после бизнес-слоя, Jackson сериализует в JSON-ответ. */

import java.time.LocalDateTime;

public record EmployeeResponse(
        long id,
        String fullName,
        String email,
        String department,
        String position,
        boolean active,
        LocalDateTime createdAt
) {
}
