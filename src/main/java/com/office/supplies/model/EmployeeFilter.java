package com.office.supplies.model;

/* REST flow: Внутренний фильтр сотрудников: REST-контроллер собирает его из query-параметров и передаёт через EmployeeController в сервис/репозиторий. */

/**
 * Параметры поиска и сортировки сотрудников.
 * null в полях означает отсутствие ограничения.
 */
public record EmployeeFilter(
        String query,
        Boolean active,
        EmployeeSortField sortBy,
        SortDirection direction
) {

    public EmployeeFilter {
        sortBy = sortBy == null ? EmployeeSortField.FULL_NAME : sortBy;
        direction = direction == null ? SortDirection.ASC : direction;
        query = query == null || query.isBlank() ? null : query.trim();
    }

    public static EmployeeFilter all() {
        return new EmployeeFilter(null, null, EmployeeSortField.FULL_NAME, SortDirection.ASC);
    }

    public static EmployeeFilter activeOnly() {
        return new EmployeeFilter(null, true, EmployeeSortField.FULL_NAME, SortDirection.ASC);
    }
}
