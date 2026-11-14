package com.office.supplies.repository.jdbc;

import com.office.supplies.db.ConnectionProvider;
import com.office.supplies.exception.DataAccessException;
import com.office.supplies.model.Employee;
import com.office.supplies.model.EmployeeFilter;
import com.office.supplies.model.EmployeeSortField;
import com.office.supplies.model.SortDirection;
import com.office.supplies.repository.EmployeeRepository;
import com.office.supplies.util.Validators;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class JdbcEmployeeRepository implements EmployeeRepository {

    private static final String COLUMNS =
            "e.id, e.full_name, e.email, e.department, e.position, e.active, e.created_at";

    private final ConnectionProvider connectionProvider;

    public JdbcEmployeeRepository(ConnectionProvider connectionProvider) {
        this.connectionProvider = connectionProvider;
    }

    @Override
    public Employee create(Employee employee) {
        String sql = """
                INSERT INTO employees (full_name, email, department, position, active)
                VALUES (?, ?, ?, ?, ?)
                RETURNING id, created_at
                """;
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, employee.fullName());
            statement.setString(2, employee.email());
            statement.setString(3, employee.department());
            statement.setString(4, employee.position());
            statement.setBoolean(5, employee.active());
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    throw new DataAccessException("Не удалось сохранить сотрудника.", null);
                }
                return new Employee(resultSet.getLong("id"), employee.fullName(), employee.email(),
                        employee.department(), employee.position(), employee.active(),
                        resultSet.getObject("created_at", LocalDateTime.class));
            }
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка при сохранении сотрудника: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean update(Employee employee) {
        String sql = """
                UPDATE employees
                SET full_name = ?, email = ?, department = ?, position = ?
                WHERE id = ?
                """;
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, employee.fullName());
            statement.setString(2, employee.email());
            statement.setString(3, employee.department());
            statement.setString(4, employee.position());
            statement.setLong(5, employee.id());
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка при обновлении сотрудника: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<Employee> findById(long id) {
        String sql = "SELECT " + COLUMNS + " FROM employees e WHERE e.id = ?";
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(mapEmployee(resultSet)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка при поиске сотрудника: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<Employee> findByEmail(String email) {
        String sql = "SELECT " + COLUMNS + " FROM employees e WHERE lower(e.email) = lower(?)";
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, email);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(mapEmployee(resultSet)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка при поиске сотрудника по email: " + e.getMessage(), e);
        }
    }

    @Override
    public List<Employee> findAll(EmployeeFilter filter) {
        StringBuilder sql = new StringBuilder("SELECT " + COLUMNS + " FROM employees e");
        List<Object> parameters = new ArrayList<>();
        List<String> conditions = new ArrayList<>();

        if (filter.query() != null) {
            String pattern = "%" + Validators.escapeLike(filter.query()) + "%";
            conditions.add("""
                    (e.full_name ILIKE ? ESCAPE '\\'
                     OR e.email ILIKE ? ESCAPE '\\'
                     OR e.department ILIKE ? ESCAPE '\\'
                     OR e.position ILIKE ? ESCAPE '\\')
                    """);
            for (int i = 0; i < 4; i++) {
                parameters.add(pattern);
            }
        }
        if (filter.active() != null) {
            conditions.add("e.active = ?");
            parameters.add(filter.active());
        }
        if (!conditions.isEmpty()) {
            sql.append(" WHERE ").append(String.join(" AND ", conditions));
        }
        sql.append(" ORDER BY ").append(sortColumn(filter.sortBy())).append(' ')
                .append(filter.direction() == SortDirection.DESC ? "DESC" : "ASC")
                .append(", e.id ASC");

        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            bind(statement, parameters);
            try (ResultSet resultSet = statement.executeQuery()) {
                List<Employee> employees = new ArrayList<>();
                while (resultSet.next()) {
                    employees.add(mapEmployee(resultSet));
                }
                return employees;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка при получении списка сотрудников: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean existsByEmail(String email, Long excludeEmployeeId) {
        String sql = """
                SELECT EXISTS(
                    SELECT 1 FROM employees
                    WHERE lower(email) = lower(?) AND id <> COALESCE(?, -1)
                )
                """;
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, email);
            statement.setObject(2, excludeEmployeeId, Types.BIGINT);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() && resultSet.getBoolean(1);
            }
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка при проверке email: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean setActive(long id, boolean active) {
        String sql = "UPDATE employees SET active = ? WHERE id = ?";
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setBoolean(1, active);
            statement.setLong(2, id);
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка при изменении активности сотрудника: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean deleteById(long id) {
        String sql = "DELETE FROM employees WHERE id = ?";
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка при удалении сотрудника: " + e.getMessage(), e);
        }
    }

    @Override
    public long count() {
        return countBySql("SELECT count(*) FROM employees");
    }

    @Override
    public long countActive() {
        return countBySql("SELECT count(*) FROM employees WHERE active = TRUE");
    }

    private long countBySql(String sql) {
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            return resultSet.next() ? resultSet.getLong(1) : 0L;
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка при подсчёте сотрудников: " + e.getMessage(), e);
        }
    }

    private static Employee mapEmployee(ResultSet resultSet) throws SQLException {
        return new Employee(
                resultSet.getLong("id"),
                resultSet.getString("full_name"),
                resultSet.getString("email"),
                resultSet.getString("department"),
                resultSet.getString("position"),
                resultSet.getBoolean("active"),
                resultSet.getObject("created_at", LocalDateTime.class)
        );
    }

    private static String sortColumn(EmployeeSortField sortField) {
        return switch (sortField) {
            case FULL_NAME -> "e.full_name";
            case DEPARTMENT -> "e.department";
            case ACTIVE -> "e.active";
            case CREATED_AT -> "e.created_at";
        };
    }

    private static void bind(PreparedStatement statement, List<Object> parameters) throws SQLException {
        for (int i = 0; i < parameters.size(); i++) {
            statement.setObject(i + 1, parameters.get(i));
        }
    }
}
