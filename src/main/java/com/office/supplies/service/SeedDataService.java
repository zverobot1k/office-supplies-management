package com.office.supplies.service;

/* REST flow: Сервис демонстрационных данных: выполняет seed-сценарий по запросу SeedController, используя bootstrap и репозитории. */

import com.office.supplies.db.ConnectionProvider;
import com.office.supplies.db.DatabaseBootstrap;
import com.office.supplies.exception.BusinessException;
import com.office.supplies.exception.DataAccessException;
import com.office.supplies.repository.EmployeeRepository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Заполняет пустую базу демонстрационными данными из db/seed.sql.
 */
public final class SeedDataService {

    private final DatabaseBootstrap databaseBootstrap;
    private final EmployeeRepository employeeRepository;
    private final ConnectionProvider connectionProvider;

    public SeedDataService(DatabaseBootstrap databaseBootstrap,
                           EmployeeRepository employeeRepository,
                           ConnectionProvider connectionProvider) {
        this.databaseBootstrap = databaseBootstrap;
        this.employeeRepository = employeeRepository;
        this.connectionProvider = connectionProvider;
    }

    public SeedResult seed() {
        if (employeeRepository.count() > 0) {
            throw new BusinessException("Демонстрационные данные не добавлены: база уже содержит сотрудников. "
                    + "Очистите таблицы или используйте текущие данные.");
        }
        databaseBootstrap.executeScript("db/seed.sql");
        return counts();
    }

    private SeedResult counts() {
        String sql = """
                SELECT (SELECT count(*) FROM employees) AS employees,
                       (SELECT count(*) FROM supply_requests) AS requests,
                       (SELECT count(*) FROM supply_items) AS items
                """;
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            if (!resultSet.next()) {
                throw new DataAccessException("Не удалось получить количество демонстрационных записей.", null);
            }
            return new SeedResult(resultSet.getInt("employees"), resultSet.getInt("requests"),
                    resultSet.getInt("items"));
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка при подсчёте демонстрационных данных: " + e.getMessage(), e);
        }
    }

    public record SeedResult(int employees, int requests, int items) {
    }
}
