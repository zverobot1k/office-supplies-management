package com.office.supplies.db;

import com.office.supplies.config.AppConfig;
import com.office.supplies.exception.DataAccessException;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.sql.Connection;
import java.sql.SQLException;

public final class HikariConnectionProvider implements ConnectionProvider {

    private final HikariDataSource dataSource;

    public HikariConnectionProvider(AppConfig config) {
        HikariConfig hikariConfig = new HikariConfig();
        hikariConfig.setJdbcUrl(config.dbUrl());
        hikariConfig.setUsername(config.dbUser());
        hikariConfig.setPassword(config.dbPassword());
        hikariConfig.setMaximumPoolSize(config.poolSize());
        hikariConfig.setMinimumIdle(1);
        hikariConfig.setConnectionTimeout(5_000);
        hikariConfig.setValidationTimeout(3_000);
        hikariConfig.setPoolName("office-supplies-pool");
        hikariConfig.setDriverClassName("org.postgresql.Driver");
        try {
            this.dataSource = new HikariDataSource(hikariConfig);
        } catch (RuntimeException e) {
            throw new DataAccessException("Не удалось подключиться к PostgreSQL (" + config.dbUrl()
                    + "). Проверьте, запущена ли база и корректны ли логин/пароль.", e);
        }
    }

    @Override
    public Connection getConnection() throws SQLException {
        return dataSource.getConnection();
    }

    @Override
    public void close() {
        dataSource.close();
    }
}
