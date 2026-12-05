package com.office.supplies.model;

/* REST flow: Доменная модель сотрудника: сервисы и репозитории используют её внутри; REST-ответ из неё строит ApiMapper, Entity она не является. */

import java.time.LocalDateTime;

public record Employee(
        long id,
        String fullName,
        String email,
        String department,
        String position,
        boolean active,
        LocalDateTime createdAt
) {
}
