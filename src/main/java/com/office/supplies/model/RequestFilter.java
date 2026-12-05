package com.office.supplies.model;

/* REST flow: Внутренний фильтр заявок: REST-контроллер собирает его из query-параметров и передаёт через RequestController в сервис/репозиторий. */

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Параметры расширенного поиска заявок.
 * null в полях означает отсутствие ограничения.
 */
public record RequestFilter(
        String query,
        RequestStatus status,
        Long employeeId,
        LocalDate dateFrom,
        LocalDate dateTo,
        BigDecimal minTotal,
        BigDecimal maxTotal,
        RequestSortField sortBy,
        SortDirection direction
) {

    public RequestFilter {
        sortBy = sortBy == null ? RequestSortField.DATE : sortBy;
        direction = direction == null ? SortDirection.DESC : direction;
        query = query == null || query.isBlank() ? null : query.trim();
    }

    public static RequestFilter all() {
        return new RequestFilter(null, null, null, null, null, null, null,
                RequestSortField.DATE, SortDirection.DESC);
    }
}
