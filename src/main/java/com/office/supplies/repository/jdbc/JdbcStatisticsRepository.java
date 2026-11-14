package com.office.supplies.repository.jdbc;

import com.office.supplies.db.ConnectionProvider;
import com.office.supplies.exception.DataAccessException;
import com.office.supplies.model.RequestStatus;
import com.office.supplies.model.stats.CategoryStat;
import com.office.supplies.model.stats.EmployeeStat;
import com.office.supplies.model.stats.MonthlyStat;
import com.office.supplies.model.stats.OverallStats;
import com.office.supplies.model.stats.StatusStat;
import com.office.supplies.repository.StatisticsRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

public final class JdbcStatisticsRepository implements StatisticsRepository {

    private final ConnectionProvider connectionProvider;

    public JdbcStatisticsRepository(ConnectionProvider connectionProvider) {
        this.connectionProvider = connectionProvider;
    }

    @Override
    public OverallStats overall() {
        String sql = """
                SELECT
                    (SELECT count(*) FROM employees) AS employee_count,
                    (SELECT count(*) FROM employees WHERE active) AS active_employee_count,
                    (SELECT count(*) FROM supply_requests) AS request_count,
                    (SELECT count(*) FROM supply_items) AS item_count,
                    (SELECT COALESCE(SUM(quantity * unit_price), 0) FROM supply_items) AS total_amount,
                    (SELECT COALESCE(AVG(request_total), 0) FROM (
                        SELECT COALESCE(SUM(si.quantity * si.unit_price), 0) AS request_total
                        FROM supply_requests r
                        LEFT JOIN supply_items si ON si.request_id = r.id
                        GROUP BY r.id
                    ) request_totals) AS average_request_amount
                """;
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            if (!resultSet.next()) {
                throw new DataAccessException("Не удалось получить общую статистику.", null);
            }
            return new OverallStats(
                    resultSet.getLong("employee_count"),
                    resultSet.getLong("active_employee_count"),
                    resultSet.getLong("request_count"),
                    resultSet.getLong("item_count"),
                    amount(resultSet.getBigDecimal("total_amount")),
                    amount(resultSet.getBigDecimal("average_request_amount"))
            );
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка при получении общей статистики: " + e.getMessage(), e);
        }
    }

    @Override
    public List<StatusStat> byStatus() {
        String sql = """
                SELECT r.status,
                       count(DISTINCT r.id) AS request_count,
                       COALESCE(SUM(si.quantity * si.unit_price), 0) AS total_amount
                FROM supply_requests r
                LEFT JOIN supply_items si ON si.request_id = r.id
                GROUP BY r.status
                """;
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            List<StatusStat> result = new ArrayList<>();
            while (resultSet.next()) {
                result.add(new StatusStat(
                        RequestStatus.fromDatabase(resultSet.getString("status")),
                        resultSet.getLong("request_count"),
                        amount(resultSet.getBigDecimal("total_amount"))
                ));
            }
            return result;
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка при получении статистики по статусам: " + e.getMessage(), e);
        }
    }

    @Override
    public List<CategoryStat> topCategories(int limit) {
        String sql = """
                SELECT si.category,
                       count(*) AS item_line_count,
                       SUM(si.quantity) AS total_quantity,
                       COALESCE(SUM(si.quantity * si.unit_price), 0) AS total_amount
                FROM supply_items si
                GROUP BY si.category
                ORDER BY total_amount DESC, si.category ASC
                LIMIT ?
                """;
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, limit);
            try (ResultSet resultSet = statement.executeQuery()) {
                List<CategoryStat> result = new ArrayList<>();
                while (resultSet.next()) {
                    result.add(new CategoryStat(
                            resultSet.getString("category"),
                            resultSet.getLong("item_line_count"),
                            resultSet.getLong("total_quantity"),
                            amount(resultSet.getBigDecimal("total_amount"))
                    ));
                }
                return result;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка при получении статистики по категориям: " + e.getMessage(), e);
        }
    }

    @Override
    public List<EmployeeStat> topEmployees(int limit) {
        String sql = """
                SELECT e.id, e.full_name, e.department,
                       count(DISTINCT r.id) AS request_count,
                       COALESCE(SUM(si.quantity * si.unit_price), 0) AS total_amount
                FROM employees e
                LEFT JOIN supply_requests r ON r.employee_id = e.id
                LEFT JOIN supply_items si ON si.request_id = r.id
                GROUP BY e.id
                HAVING count(r.id) > 0
                ORDER BY total_amount DESC, request_count DESC, e.full_name ASC
                LIMIT ?
                """;
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, limit);
            try (ResultSet resultSet = statement.executeQuery()) {
                List<EmployeeStat> result = new ArrayList<>();
                while (resultSet.next()) {
                    result.add(new EmployeeStat(
                            resultSet.getLong("id"),
                            resultSet.getString("full_name"),
                            resultSet.getString("department"),
                            resultSet.getLong("request_count"),
                            amount(resultSet.getBigDecimal("total_amount"))
                    ));
                }
                return result;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка при получении статистики по сотрудникам: " + e.getMessage(), e);
        }
    }

    @Override
    public List<MonthlyStat> monthly(YearMonth fromMonth) {
        String sql = """
                SELECT to_char(date_trunc('month', r.request_date), 'YYYY-MM') AS month,
                       count(DISTINCT r.id) AS request_count,
                       COALESCE(SUM(si.quantity * si.unit_price), 0) AS total_amount
                FROM supply_requests r
                LEFT JOIN supply_items si ON si.request_id = r.id
                WHERE r.request_date >= ?
                GROUP BY date_trunc('month', r.request_date)
                ORDER BY date_trunc('month', r.request_date)
                """;
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, fromMonth.atDay(1));
            try (ResultSet resultSet = statement.executeQuery()) {
                List<MonthlyStat> result = new ArrayList<>();
                while (resultSet.next()) {
                    result.add(new MonthlyStat(
                            YearMonth.parse(resultSet.getString("month")),
                            resultSet.getLong("request_count"),
                            amount(resultSet.getBigDecimal("total_amount"))
                    ));
                }
                return result;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка при получении статистики по месяцам: " + e.getMessage(), e);
        }
    }

    private static BigDecimal amount(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }
}
