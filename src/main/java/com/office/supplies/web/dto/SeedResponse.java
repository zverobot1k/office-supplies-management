package com.office.supplies.web.dto;

/**
 * Результат административного заполнения демонстрационными данными.
 */
public record SeedResponse(
        int employees,
        int requests,
        int items
) {
}
