package com.office.supplies.web.dto;

/* REST flow: Выходной REST DTO: ApiMapper формирует его после бизнес-слоя, Jackson сериализует в JSON-ответ. */

/**
 * Результат административного заполнения демонстрационными данными.
 */
public record SeedResponse(
        int employees,
        int requests,
        int items
) {
}
