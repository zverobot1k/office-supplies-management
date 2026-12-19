package com.office.supplies.web.mobile;

/* REST flow: Дополнительные данные мобильного API: архивный признак, теги, заметки, пагинация, CSV-строки и аналитика. */

import com.office.supplies.model.RequestStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
public class RequestExtrasRepository {

    private final JdbcTemplate jdbcTemplate;

    public RequestExtrasRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // ------------------------------------------------------------------ архив

    public Optional<Boolean> findArchived(long requestId) {
        List<Boolean> values = jdbcTemplate.query(
                "SELECT archived FROM supply_requests WHERE id = ?",
                (rs, rowNum) -> rs.getBoolean("archived"), requestId);
        return values.stream().findFirst();
    }

    public boolean setArchived(long requestId, boolean archived) {
        return jdbcTemplate.update("""
                        UPDATE supply_requests
                        SET archived = ?, updated_at = CURRENT_TIMESTAMP
                        WHERE id = ?
                        """, archived, requestId) > 0;
    }

    // ------------------------------------------------------------------- теги

    public List<String> findTags(long requestId) {
        return jdbcTemplate.query("""
                        SELECT tag FROM request_tags
                        WHERE request_id = ?
                        ORDER BY lower(tag)
                        """,
                (rs, rowNum) -> rs.getString("tag"), requestId);
    }

    public boolean addTag(long requestId, String tag) {
        return jdbcTemplate.update("""
                        INSERT INTO request_tags (request_id, tag)
                        VALUES (?, ?)
                        ON CONFLICT DO NOTHING
                        """, requestId, tag) > 0;
    }

    public boolean removeTag(long requestId, String tag) {
        return jdbcTemplate.update("""
                        DELETE FROM request_tags
                        WHERE request_id = ? AND lower(tag) = lower(?)
                        """, requestId, tag) > 0;
    }

    // ----------------------------------------------------------------- заметки

    public List<MobileDtos.NoteResponse> findNotes(long requestId) {
        return jdbcTemplate.query("""
                        SELECT id, request_id, author, body, pinned, created_at, updated_at
                        FROM request_notes
                        WHERE request_id = ?
                        ORDER BY pinned DESC, created_at DESC, id DESC
                        """, NOTE_MAPPER, requestId);
    }

    public Optional<MobileDtos.NoteResponse> findNote(long requestId, long noteId) {
        return jdbcTemplate.query("""
                        SELECT id, request_id, author, body, pinned, created_at, updated_at
                        FROM request_notes
                        WHERE request_id = ? AND id = ?
                        """, NOTE_MAPPER, requestId, noteId).stream().findFirst();
    }

    public MobileDtos.NoteResponse addNote(long requestId, String author, String body, boolean pinned) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement statement = connection.prepareStatement("""
                            INSERT INTO request_notes (request_id, author, body, pinned)
                            VALUES (?, ?, ?, ?)
                            """, new String[]{"id"});
            statement.setLong(1, requestId);
            statement.setString(2, author);
            statement.setString(3, body);
            statement.setBoolean(4, pinned);
            return statement;
        }, keyHolder);
        Number key = keyHolder.getKey();
        long noteId = key == null ? 0 : key.longValue();
        return findNote(requestId, noteId).orElseThrow();
    }

    public boolean updateNote(long requestId, long noteId, String body, boolean pinned) {
        return jdbcTemplate.update("""
                        UPDATE request_notes
                        SET body = ?, pinned = ?, updated_at = CURRENT_TIMESTAMP
                        WHERE request_id = ? AND id = ?
                        """, body, pinned, requestId, noteId) > 0;
    }

    public boolean deleteNote(long requestId, long noteId) {
        return jdbcTemplate.update("""
                        DELETE FROM request_notes
                        WHERE request_id = ? AND id = ?
                        """, requestId, noteId) > 0;
    }

    public long countNotes(long requestId) {
        Long count = jdbcTemplate.queryForObject("""
                SELECT count(*) FROM request_notes WHERE request_id = ?
                """, Long.class, requestId);
        return count == null ? 0 : count;
    }

    // ------------------------------------------------------- пагинация списка

    public MobileDtos.PageResponse<MobileDtos.RequestListItem> findPage(
            String query, RequestStatus status, Long employeeId,
            LocalDate dateFrom, LocalDate dateTo, BigDecimal minTotal, BigDecimal maxTotal,
            Boolean archived, String tag, String sortBy, String direction, int page, int size) {
        RequestFilterSql.Built filter = RequestFilterSql.build(query, status, employeeId,
                dateFrom, dateTo, minTotal, maxTotal, archived, tag);

        List<Object> countParams = new ArrayList<>(filter.whereParams());
        countParams.addAll(filter.havingParams());
        Long total = jdbcTemplate.queryForObject("""
                        SELECT count(*) FROM (
                            SELECT r.id
                            FROM supply_requests r
                            JOIN employees e ON e.id = r.employee_id
                            LEFT JOIN supply_items si ON si.request_id = r.id
                        """ + filter.where() + " " + """
                            GROUP BY r.id, e.id
                        """ + filter.having() + """
                        ) grouped
                        """, Long.class, countParams.toArray());
        long totalElements = total == null ? 0 : total;

        List<Object> pageParams = new ArrayList<>(filter.whereParams());
        pageParams.addAll(filter.havingParams());
        pageParams.add(size);
        pageParams.add((long) page * size);
        List<MobileDtos.RequestListItem> content = jdbcTemplate.query("""
                        SELECT r.id, r.employee_id, e.full_name AS employee_name,
                               e.department AS employee_department, r.request_date, r.status,
                               r.comment, count(si.id) AS item_count,
                               COALESCE(SUM(si.quantity * si.unit_price), 0) AS total,
                               r.archived
                        FROM supply_requests r
                        JOIN employees e ON e.id = r.employee_id
                        LEFT JOIN supply_items si ON si.request_id = r.id
                        """ + filter.where() + " " + """
                        GROUP BY r.id, e.id
                        """ + filter.having() + RequestFilterSql.orderBy(sortBy, direction) + """
                         LIMIT ? OFFSET ?
                        """, LIST_ITEM_MAPPER, pageParams.toArray());
        return MobileDtos.PageResponse.of(content, page, size, totalElements);
    }

    // ------------------------------------------------------------- CSV-строки

    public List<CsvRow> findCsvRows(String query, RequestStatus status, Long employeeId,
                                    LocalDate dateFrom, LocalDate dateTo, Boolean archived, String tag) {
        RequestFilterSql.Built filter = RequestFilterSql.build(query, status, employeeId,
                dateFrom, dateTo, null, null, archived, tag);
        return jdbcTemplate.query("""
                        SELECT r.id, r.request_date, e.email AS employee_email, r.comment,
                               r.status, r.archived,
                               (SELECT string_agg(rt.tag, ';' ORDER BY lower(rt.tag))
                                FROM request_tags rt WHERE rt.request_id = r.id) AS tags,
                               si.name AS item_name, si.category AS item_category,
                               si.quantity AS item_quantity, si.unit AS item_unit,
                               si.unit_price AS item_unit_price
                        FROM supply_requests r
                        JOIN employees e ON e.id = r.employee_id
                        LEFT JOIN supply_items si ON si.request_id = r.id
                        """ + filter.where() + " " + """
                        ORDER BY r.id ASC, si.id ASC
                        """, CSV_ROW_MAPPER, filter.whereParams().toArray());
    }

    // -------------------------------------------------------------- аналитика

    public MobileDtos.StatsOverview overview() {
        Object[] counts = jdbcTemplate.queryForObject("""
                        SELECT count(*) AS total,
                               count(*) FILTER (WHERE NOT archived) AS active,
                               count(*) FILTER (WHERE archived) AS archived,
                               count(*) FILTER (WHERE comment IS NOT NULL
                                                AND btrim(comment) <> '') AS with_comment
                        FROM supply_requests
                        """, (rs, rowNum) -> new Object[]{
                        rs.getLong("total"), rs.getLong("active"),
                        rs.getLong("archived"), rs.getLong("with_comment")});
        Object[] amounts = jdbcTemplate.queryForObject("""
                        SELECT COALESCE(SUM(request_total), 0) AS total_amount,
                               COALESCE(AVG(request_total), 0) AS average_total
                        FROM (
                            SELECT COALESCE(SUM(si.quantity * si.unit_price), 0) AS request_total
                            FROM supply_requests r
                            LEFT JOIN supply_items si ON si.request_id = r.id
                            GROUP BY r.id
                        ) request_totals
                        """, (rs, rowNum) -> new Object[]{
                        rs.getBigDecimal("total_amount"), rs.getBigDecimal("average_total")});
        return new MobileDtos.StatsOverview(
                number(counts[0]), number(counts[1]), number(counts[2]), number(counts[3]),
                amount((BigDecimal) amounts[0]), amount((BigDecimal) amounts[1]));
    }

    public List<MobileDtos.TotalBucket> totalBuckets() {
        List<MobileDtos.TotalBucket> rows = jdbcTemplate.query("""
                        SELECT label, count(*) AS request_count,
                               COALESCE(SUM(request_total), 0) AS total_amount
                        FROM (
                            SELECT CASE
                                       WHEN request_total < 1000 THEN 'До 1 000'
                                       WHEN request_total < 5000 THEN '1 000 – 5 000'
                                       WHEN request_total < 20000 THEN '5 000 – 20 000'
                                       ELSE 'Свыше 20 000'
                                   END AS label,
                                   request_total
                            FROM (
                                SELECT COALESCE(SUM(si.quantity * si.unit_price), 0) AS request_total
                                FROM supply_requests r
                                LEFT JOIN supply_items si ON si.request_id = r.id
                                GROUP BY r.id
                            ) request_totals
                        ) labelled
                        GROUP BY label
                        """, (rs, rowNum) -> new MobileDtos.TotalBucket(
                        rs.getString("label"),
                        rs.getLong("request_count"),
                        amount(rs.getBigDecimal("total_amount"))));
        List<String> order = List.of("До 1 000", "1 000 – 5 000", "5 000 – 20 000", "Свыше 20 000");
        List<MobileDtos.TotalBucket> result = new ArrayList<>();
        for (String label : order) {
            result.add(rows.stream().filter(row -> label.equals(row.label())).findFirst()
                    .orElse(new MobileDtos.TotalBucket(label, 0, BigDecimal.ZERO.setScale(2))));
        }
        return result;
    }

    // ------------------------------------------------------------------ mapper

    private static final RowMapper<MobileDtos.RequestListItem> LIST_ITEM_MAPPER =
            (rs, rowNum) -> {
                RequestStatus status = RequestStatus.fromDatabase(rs.getString("status"));
                return new MobileDtos.RequestListItem(
                        rs.getLong("id"),
                        rs.getLong("employee_id"),
                        rs.getString("employee_name"),
                        rs.getString("employee_department"),
                        rs.getDate("request_date").toLocalDate(),
                        status,
                        status.displayName(),
                        rs.getInt("item_count"),
                        amount(rs.getBigDecimal("total")),
                        rs.getString("comment"),
                        rs.getBoolean("archived"));
            };

    private static final RowMapper<MobileDtos.NoteResponse> NOTE_MAPPER =
            (rs, rowNum) -> new MobileDtos.NoteResponse(
                    rs.getLong("id"),
                    rs.getLong("request_id"),
                    rs.getString("author"),
                    rs.getString("body"),
                    rs.getBoolean("pinned"),
                    toLocalDateTime(rs.getTimestamp("created_at")),
                    toLocalDateTime(rs.getTimestamp("updated_at")));

    private static final RowMapper<CsvRow> CSV_ROW_MAPPER =
            (rs, rowNum) -> new CsvRow(
                    rs.getLong("id"),
                    rs.getDate("request_date").toLocalDate(),
                    rs.getString("employee_email"),
                    rs.getString("comment"),
                    RequestStatus.fromDatabase(rs.getString("status")),
                    rs.getBoolean("archived"),
                    rs.getString("tags"),
                    rs.getString("item_name"),
                    rs.getString("item_category"),
                    rs.getInt("item_quantity"),
                    rs.getString("item_unit"),
                    rs.getBigDecimal("item_unit_price"));

    public record CsvRow(
            long requestId,
            LocalDate requestDate,
            String employeeEmail,
            String comment,
            RequestStatus status,
            boolean archived,
            String tags,
            String itemName,
            String itemCategory,
            int itemQuantity,
            String itemUnit,
            BigDecimal itemUnitPrice) {
    }

    private static LocalDateTime toLocalDateTime(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toLocalDateTime();
    }

    private static long number(Object value) {
        return ((Number) value).longValue();
    }

    private static BigDecimal amount(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, java.math.RoundingMode.HALF_UP);
    }
}
