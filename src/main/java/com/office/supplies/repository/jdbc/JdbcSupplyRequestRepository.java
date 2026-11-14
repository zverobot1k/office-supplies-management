package com.office.supplies.repository.jdbc;

import com.office.supplies.db.ConnectionProvider;
import com.office.supplies.exception.DataAccessException;
import com.office.supplies.model.RequestFilter;
import com.office.supplies.model.RequestSortField;
import com.office.supplies.model.RequestStatus;
import com.office.supplies.model.RequestSummary;
import com.office.supplies.model.SortDirection;
import com.office.supplies.model.SupplyItem;
import com.office.supplies.model.SupplyRequest;
import com.office.supplies.repository.SupplyRequestRepository;
import com.office.supplies.util.Validators;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class JdbcSupplyRequestRepository implements SupplyRequestRepository {

    private final ConnectionProvider connectionProvider;

    public JdbcSupplyRequestRepository(ConnectionProvider connectionProvider) {
        this.connectionProvider = connectionProvider;
    }

    @Override
    public SupplyRequest create(SupplyRequest request) {
        String requestSql = """
                INSERT INTO supply_requests (employee_id, request_date, status, comment)
                VALUES (?, ?, ?, ?)
                RETURNING id, created_at, updated_at
                """;
        String itemSql = """
                INSERT INTO supply_items (request_id, name, category, quantity, unit, unit_price)
                VALUES (?, ?, ?, ?, ?, ?)
                RETURNING id, created_at
                """;

        try (Connection connection = connectionProvider.getConnection()) {
            boolean previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                long requestId;
                LocalDateTime createdAt;
                LocalDateTime updatedAt;
                try (PreparedStatement statement = connection.prepareStatement(requestSql)) {
                    statement.setLong(1, request.employeeId());
                    statement.setObject(2, request.requestDate());
                    statement.setString(3, request.status().name());
                    statement.setString(4, request.comment());
                    try (ResultSet resultSet = statement.executeQuery()) {
                        if (!resultSet.next()) {
                            throw new SQLException("INSERT не вернул идентификатор заявки");
                        }
                        requestId = resultSet.getLong("id");
                        createdAt = resultSet.getObject("created_at", LocalDateTime.class);
                        updatedAt = resultSet.getObject("updated_at", LocalDateTime.class);
                    }
                }

                List<SupplyItem> savedItems = new ArrayList<>();
                try (PreparedStatement statement = connection.prepareStatement(itemSql)) {
                    for (SupplyItem item : request.items()) {
                        statement.setLong(1, requestId);
                        statement.setString(2, item.name());
                        statement.setString(3, item.category());
                        statement.setInt(4, item.quantity());
                        statement.setString(5, item.unit());
                        statement.setBigDecimal(6, item.unitPrice());
                        try (ResultSet resultSet = statement.executeQuery()) {
                            if (!resultSet.next()) {
                                throw new SQLException("INSERT не вернул идентификатор позиции");
                            }
                            savedItems.add(new SupplyItem(
                                    resultSet.getLong("id"), requestId, item.name(), item.category(),
                                    item.quantity(), item.unit(), item.unitPrice(),
                                    resultSet.getObject("created_at", LocalDateTime.class)
                            ));
                        }
                    }
                }

                connection.commit();
                return new SupplyRequest(requestId, request.employeeId(), request.employeeName(),
                        request.employeeDepartment(), request.requestDate(), request.status(),
                        request.comment(), createdAt, updatedAt, savedItems);
            } catch (SQLException e) {
                rollbackQuietly(connection, e);
                throw e;
            } finally {
                connection.setAutoCommit(previousAutoCommit);
            }
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка при сохранении заявки: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<SupplyRequest> findById(long id) {
        String requestSql = """
                SELECT r.id, r.employee_id, e.full_name, e.department, r.request_date, r.status,
                       r.comment, r.created_at, r.updated_at
                FROM supply_requests r
                JOIN employees e ON e.id = r.employee_id
                WHERE r.id = ?
                """;
        String itemsSql = """
                SELECT id, request_id, name, category, quantity, unit, unit_price, created_at
                FROM supply_items
                WHERE request_id = ?
                ORDER BY id
                """;
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement requestStatement = connection.prepareStatement(requestSql);
             PreparedStatement itemsStatement = connection.prepareStatement(itemsSql)) {
            requestStatement.setLong(1, id);
            try (ResultSet resultSet = requestStatement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }
                itemsStatement.setLong(1, id);
                List<SupplyItem> items = new ArrayList<>();
                try (ResultSet itemResult = itemsStatement.executeQuery()) {
                    while (itemResult.next()) {
                        items.add(mapItem(itemResult));
                    }
                }
                return Optional.of(new SupplyRequest(
                        resultSet.getLong("id"),
                        resultSet.getLong("employee_id"),
                        resultSet.getString("full_name"),
                        resultSet.getString("department"),
                        resultSet.getObject("request_date", LocalDate.class),
                        RequestStatus.fromDatabase(resultSet.getString("status")),
                        resultSet.getString("comment"),
                        resultSet.getObject("created_at", LocalDateTime.class),
                        resultSet.getObject("updated_at", LocalDateTime.class),
                        items
                ));
            }
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка при загрузке заявки: " + e.getMessage(), e);
        }
    }

    @Override
    public List<RequestSummary> findAll(RequestFilter filter) {
        StringBuilder sql = new StringBuilder("""
                SELECT r.id, r.employee_id, e.full_name, e.department, r.request_date, r.status, r.comment,
                       COUNT(si.id) AS item_count,
                       COALESCE(SUM(si.quantity * si.unit_price), 0) AS total
                FROM supply_requests r
                JOIN employees e ON e.id = r.employee_id
                LEFT JOIN supply_items si ON si.request_id = r.id
                """);
        List<Object> parameters = new ArrayList<>();
        List<String> conditions = buildConditions(filter, parameters);
        List<String> having = buildHaving(filter, parameters);

        if (!conditions.isEmpty()) {
            sql.append(" WHERE ").append(String.join(" AND ", conditions));
        }
        sql.append(" GROUP BY r.id, e.id");
        if (!having.isEmpty()) {
            sql.append(" HAVING ").append(String.join(" AND ", having));
        }
        sql.append(" ORDER BY ").append(sortExpression(filter.sortBy())).append(' ')
                .append(filter.direction() == SortDirection.DESC ? "DESC" : "ASC")
                .append(", r.id DESC");

        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            bind(statement, parameters);
            try (ResultSet resultSet = statement.executeQuery()) {
                List<RequestSummary> requests = new ArrayList<>();
                while (resultSet.next()) {
                    requests.add(new RequestSummary(
                            resultSet.getLong("id"),
                            resultSet.getLong("employee_id"),
                            resultSet.getString("full_name"),
                            resultSet.getString("department"),
                            resultSet.getObject("request_date", LocalDate.class),
                            RequestStatus.fromDatabase(resultSet.getString("status")),
                            resultSet.getInt("item_count"),
                            resultSet.getBigDecimal("total").setScale(2, RoundingMode.HALF_UP),
                            resultSet.getString("comment")
                    ));
                }
                return requests;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка при поиске заявок: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean updateRequest(long id, LocalDate requestDate, String comment) {
        String sql = """
                UPDATE supply_requests
                SET request_date = ?, comment = ?, updated_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """;
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, requestDate);
            statement.setString(2, comment);
            statement.setLong(3, id);
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка при обновлении заявки: " + e.getMessage(), e);
        }
    }

    @Override
    public SupplyItem addItem(long requestId, SupplyItem item) {
        String sql = """
                INSERT INTO supply_items (request_id, name, category, quantity, unit, unit_price)
                VALUES (?, ?, ?, ?, ?, ?)
                RETURNING id, created_at
                """;
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, requestId);
            statement.setString(2, item.name());
            statement.setString(3, item.category());
            statement.setInt(4, item.quantity());
            statement.setString(5, item.unit());
            statement.setBigDecimal(6, item.unitPrice());
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    throw new DataAccessException("Не удалось добавить позицию заявки.", null);
                }
                return new SupplyItem(resultSet.getLong("id"), requestId, item.name(), item.category(),
                        item.quantity(), item.unit(), item.unitPrice(),
                        resultSet.getObject("created_at", LocalDateTime.class));
            }
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка при добавлении позиции: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<SupplyItem> findItemById(long itemId) {
        String sql = """
                SELECT id, request_id, name, category, quantity, unit, unit_price, created_at
                FROM supply_items WHERE id = ?
                """;
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, itemId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(mapItem(resultSet)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка при поиске позиции заявки: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean updateItem(SupplyItem item) {
        String sql = """
                UPDATE supply_items
                SET name = ?, category = ?, quantity = ?, unit = ?, unit_price = ?
                WHERE id = ?
                """;
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, item.name());
            statement.setString(2, item.category());
            statement.setInt(3, item.quantity());
            statement.setString(4, item.unit());
            statement.setBigDecimal(5, item.unitPrice());
            statement.setLong(6, item.id());
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка при обновлении позиции: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean deleteItem(long itemId) {
        String sql = "DELETE FROM supply_items WHERE id = ?";
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, itemId);
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка при удалении позиции: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean updateStatus(long requestId, RequestStatus status) {
        String sql = """
                UPDATE supply_requests
                SET status = ?, updated_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """;
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, status.name());
            statement.setLong(2, requestId);
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка при изменении статуса заявки: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean delete(long requestId) {
        String sql = "DELETE FROM supply_requests WHERE id = ?";
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, requestId);
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка при удалении заявки: " + e.getMessage(), e);
        }
    }

    @Override
    public long countByEmployeeId(long employeeId) {
        String sql = "SELECT count(*) FROM supply_requests WHERE employee_id = ?";
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, employeeId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getLong(1) : 0L;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка при подсчёте заявок сотрудника: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean existsItemName(long requestId, String itemName, Long excludeItemId) {
        String sql = """
                SELECT EXISTS(
                    SELECT 1 FROM supply_items
                    WHERE request_id = ? AND lower(name) = lower(?) AND id <> COALESCE(?, -1)
                )
                """;
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, requestId);
            statement.setString(2, itemName);
            statement.setObject(3, excludeItemId, Types.BIGINT);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() && resultSet.getBoolean(1);
            }
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка при проверке названия позиции: " + e.getMessage(), e);
        }
    }

    @Override
    public long count() {
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT count(*) FROM supply_requests");
             ResultSet resultSet = statement.executeQuery()) {
            return resultSet.next() ? resultSet.getLong(1) : 0L;
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка при подсчёте заявок: " + e.getMessage(), e);
        }
    }

    private static List<String> buildConditions(RequestFilter filter, List<Object> parameters) {
        List<String> conditions = new ArrayList<>();
        if (filter.status() != null) {
            conditions.add("r.status = ?");
            parameters.add(filter.status().name());
        }
        if (filter.employeeId() != null) {
            conditions.add("r.employee_id = ?");
            parameters.add(filter.employeeId());
        }
        if (filter.dateFrom() != null) {
            conditions.add("r.request_date >= ?");
            parameters.add(filter.dateFrom());
        }
        if (filter.dateTo() != null) {
            conditions.add("r.request_date <= ?");
            parameters.add(filter.dateTo());
        }
        if (filter.query() != null) {
            String pattern = "%" + Validators.escapeLike(filter.query()) + "%";
            conditions.add("""
                    (r.comment ILIKE ? ESCAPE '\\'
                     OR e.full_name ILIKE ? ESCAPE '\\'
                     OR e.email ILIKE ? ESCAPE '\\'
                     OR EXISTS (
                         SELECT 1 FROM supply_items search_item
                         WHERE search_item.request_id = r.id
                           AND (search_item.name ILIKE ? ESCAPE '\\'
                                OR search_item.category ILIKE ? ESCAPE '\\')
                     ))
                    """);
            for (int i = 0; i < 5; i++) {
                parameters.add(pattern);
            }
        }
        return conditions;
    }

    private static List<String> buildHaving(RequestFilter filter, List<Object> parameters) {
        List<String> having = new ArrayList<>();
        if (filter.minTotal() != null) {
            having.add("COALESCE(SUM(si.quantity * si.unit_price), 0) >= ?");
            parameters.add(filter.minTotal());
        }
        if (filter.maxTotal() != null) {
            having.add("COALESCE(SUM(si.quantity * si.unit_price), 0) <= ?");
            parameters.add(filter.maxTotal());
        }
        return having;
    }

    private static String sortExpression(RequestSortField sortField) {
        return switch (sortField) {
            case DATE -> "r.request_date";
            case TOTAL -> "COALESCE(SUM(si.quantity * si.unit_price), 0)";
            case EMPLOYEE -> "e.full_name";
            case ID -> "r.id";
            case STATUS -> """
                    CASE r.status
                        WHEN 'NEW' THEN 1
                        WHEN 'APPROVED' THEN 2
                        WHEN 'COMPLETED' THEN 3
                        WHEN 'CANCELLED' THEN 4
                        WHEN 'REJECTED' THEN 5
                        ELSE 6
                    END
                    """;
        };
    }

    private static SupplyItem mapItem(ResultSet resultSet) throws SQLException {
        return new SupplyItem(
                resultSet.getLong("id"),
                resultSet.getLong("request_id"),
                resultSet.getString("name"),
                resultSet.getString("category"),
                resultSet.getInt("quantity"),
                resultSet.getString("unit"),
                resultSet.getBigDecimal("unit_price"),
                resultSet.getObject("created_at", LocalDateTime.class)
        );
    }

    private static void bind(PreparedStatement statement, List<Object> parameters) throws SQLException {
        for (int i = 0; i < parameters.size(); i++) {
            statement.setObject(i + 1, parameters.get(i));
        }
    }

    private static void rollbackQuietly(Connection connection, SQLException cause) {
        try {
            connection.rollback();
        } catch (SQLException rollbackError) {
            cause.addSuppressed(rollbackError);
        }
    }
}
