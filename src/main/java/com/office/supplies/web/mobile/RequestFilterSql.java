package com.office.supplies.web.mobile;

/* REST flow: Собирает SQL-условия фильтра заявок для пагинации и CSV-экспорта, чтобы правила поиска не дублировались. */

import com.office.supplies.model.RequestStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

final class RequestFilterSql {

    private RequestFilterSql() {
    }

    record Built(String where, String having, List<Object> whereParams, List<Object> havingParams) {
    }

    static Built build(String query, RequestStatus status, Long employeeId,
                       LocalDate dateFrom, LocalDate dateTo,
                       BigDecimal minTotal, BigDecimal maxTotal,
                       Boolean archived, String tag) {
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        List<Object> whereParams = new ArrayList<>();
        if (status != null) {
            where.append(" AND r.status = ?");
            whereParams.add(status.name());
        }
        if (employeeId != null) {
            where.append(" AND r.employee_id = ?");
            whereParams.add(employeeId);
        }
        if (dateFrom != null) {
            where.append(" AND r.request_date >= ?");
            whereParams.add(dateFrom);
        }
        if (dateTo != null) {
            where.append(" AND r.request_date <= ?");
            whereParams.add(dateTo);
        }
        if (archived != null) {
            where.append(" AND r.archived = ?");
            whereParams.add(archived);
        }
        if (query != null && !query.isBlank()) {
            where.append("""
                     AND (r.comment ILIKE ? ESCAPE '\\'
                          OR e.full_name ILIKE ? ESCAPE '\\'
                          OR e.email ILIKE ? ESCAPE '\\'
                          OR EXISTS (
                              SELECT 1 FROM supply_items search_item
                              WHERE search_item.request_id = r.id
                                AND (search_item.name ILIKE ? ESCAPE '\\'
                                     OR search_item.category ILIKE ? ESCAPE '\\')))
                    """);
            String pattern = "%" + escapeLike(query.trim()) + "%";
            for (int i = 0; i < 5; i++) {
                whereParams.add(pattern);
            }
        }
        if (tag != null && !tag.isBlank()) {
            where.append("""
                     AND EXISTS (
                         SELECT 1 FROM request_tags rt
                         WHERE rt.request_id = r.id AND lower(rt.tag) = lower(?))
                    """);
            whereParams.add(tag.trim());
        }

        StringBuilder having = new StringBuilder();
        List<Object> havingParams = new ArrayList<>();
        if (minTotal != null) {
            having.append(" HAVING COALESCE(SUM(si.quantity * si.unit_price), 0) >= ?");
            havingParams.add(minTotal);
        }
        if (maxTotal != null) {
            having.append(having.isEmpty() ? " HAVING " : " AND ")
                    .append("COALESCE(SUM(si.quantity * si.unit_price), 0) <= ?");
            havingParams.add(maxTotal);
        }
        return new Built(where.toString(), having.toString(), whereParams, havingParams);
    }

    static String orderBy(String sortBy, String direction) {
        String column = switch (sortBy == null ? "" : sortBy.toUpperCase()) {
            case "TOTAL" -> "total";
            case "EMPLOYEE" -> "employee_name";
            case "STATUS" -> """
                    CASE status
                        WHEN 'NEW' THEN 1
                        WHEN 'APPROVED' THEN 2
                        WHEN 'COMPLETED' THEN 3
                        WHEN 'CANCELLED' THEN 4
                        WHEN 'REJECTED' THEN 5
                        ELSE 6
                    END
                    """;
            case "ID" -> "id";
            default -> "request_date";
        };
        String normalizedDirection = "ASC".equalsIgnoreCase(direction) ? "ASC" : "DESC";
        return " ORDER BY " + column + " " + normalizedDirection + ", id DESC";
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
