package com.office.supplies.db;

/* REST flow: CoreConfiguration запускает bootstrap схемы до создания SessionFactory и при старте API. */

import com.office.supplies.exception.DataAccessException;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

/**
 * Создаёт схему БД при запуске приложения.
 * DDL написан идемпотентно, поэтому повторные запуски безопасны.
 */
public final class DatabaseBootstrap {

    private final ConnectionProvider connectionProvider;

    public DatabaseBootstrap(ConnectionProvider connectionProvider) {
        this.connectionProvider = connectionProvider;
    }

    public void initializeSchema() {
        executeScript("db/schema.sql");
    }

    public void executeScript(String resourcePath) {
        List<String> statements = SqlScripts.split(SqlScripts.readResource(resourcePath));
        try (Connection connection = connectionProvider.getConnection()) {
            boolean previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try (Statement statement = connection.createStatement()) {
                for (String sql : statements) {
                    statement.execute(sql);
                }
                connection.commit();
            } catch (SQLException e) {
                rollbackQuietly(connection, e);
                throw new DataAccessException("Не удалось выполнить SQL-скрипт " + resourcePath + ": "
                        + e.getMessage(), e);
            } finally {
                connection.setAutoCommit(previousAutoCommit);
            }
        } catch (SQLException e) {
            throw new DataAccessException("Нет соединения с базой данных. Проверьте, запущен ли PostgreSQL "
                    + "и корректны ли параметры подключения.", e);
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
