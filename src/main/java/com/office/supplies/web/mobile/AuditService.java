package com.office.supplies.web.mobile;

/* REST flow: Журнал аудита: пишет события действий пользователей и отдаёт их администратору с поиском и пагинацией. */

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

@Service
public class AuditService {

    private static final Logger LOGGER = LoggerFactory.getLogger(AuditService.class);

    private static final RowMapper<MobileDtos.AuditEventResponse> ROW_MAPPER =
            AuditService::mapRow;

    private final JdbcTemplate jdbcTemplate;

    public AuditService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Записывает событие. Ошибка аудита не должна ломать основной запрос.
     */
    public void record(String actor, String action, String entityType, Long entityId, String details) {
        try {
            jdbcTemplate.update("""
                            INSERT INTO audit_events (actor, action, entity_type, entity_id, details)
                            VALUES (?, ?, ?, ?, ?)
                            """,
                    normalize(actor, 80, "system"),
                    normalize(action, 40, "UNKNOWN"),
                    normalize(entityType, 40, "ENTITY"),
                    entityId,
                    normalize(details, 500, null));
        } catch (RuntimeException exception) {
            LOGGER.warn("Не удалось записать событие аудита: {}", exception.getMessage());
        }
    }

    public MobileDtos.PageResponse<MobileDtos.AuditEventResponse> search(
            String query, String action, int page, int size) {
        String normalizedQuery = blankToNull(query);
        String normalizedAction = blankToNull(action);
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        List<Object> params = new ArrayList<>();
        if (normalizedQuery != null) {
            where.append("""
                     AND (actor ILIKE ? ESCAPE '\\'
                          OR action ILIKE ? ESCAPE '\\'
                          OR entity_type ILIKE ? ESCAPE '\\'
                          OR details ILIKE ? ESCAPE '\\')
                    """);
            String pattern = "%" + escapeLike(normalizedQuery) + "%";
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
        }
        if (normalizedAction != null) {
            where.append(" AND upper(action) = upper(?)");
            params.add(normalizedAction);
        }

        Long total = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM audit_events" + where, Long.class, params.toArray());
        long totalElements = total == null ? 0 : total;

        List<Object> pageParams = new ArrayList<>(params);
        pageParams.add(size);
        pageParams.add((long) page * size);
        List<MobileDtos.AuditEventResponse> content = jdbcTemplate.query("""
                        SELECT id, actor, action, entity_type, entity_id, details, created_at
                        FROM audit_events
                        """ + where + " ORDER BY created_at DESC, id DESC LIMIT ? OFFSET ?",
                ROW_MAPPER, pageParams.toArray());
        return MobileDtos.PageResponse.of(content, page, size, totalElements);
    }

    private static MobileDtos.AuditEventResponse mapRow(ResultSet rs, int rowNum) throws SQLException {
        long entityIdValue = rs.getLong("entity_id");
        Long entityId = rs.wasNull() ? null : entityIdValue;
        return new MobileDtos.AuditEventResponse(
                rs.getLong("id"),
                rs.getString("actor"),
                rs.getString("action"),
                rs.getString("entity_type"),
                entityId,
                rs.getString("details"),
                rs.getTimestamp("created_at").toLocalDateTime());
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static String normalize(String value, int maxLength, String fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        String trimmed = value.trim();
        return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength);
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
