package com.office.supplies.web.db;

import com.office.supplies.db.ConnectionProvider;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Objects;

/**
 * Адаптер между Spring-управляемым {@link DataSource} и существующей
 * абстракцией {@link ConnectionProvider}.
 *
 * <p>Так переиспользуются JDBC-репозитории КР №1: они не знают, что пул
 * соединений создаёт Spring Boot. Закрывать DataSource здесь не нужно —
 * его жизненным циклом управляет контейнер Spring.</p>
 */
public final class DataSourceConnectionProvider implements ConnectionProvider {

    private final DataSource dataSource;

    public DataSourceConnectionProvider(DataSource dataSource) {
        this.dataSource = Objects.requireNonNull(dataSource, "dataSource");
    }

    @Override
    public Connection getConnection() throws SQLException {
        return dataSource.getConnection();
    }

    @Override
    public void close() {
        // DataSource закрывает Spring при завершении контекста.
    }
}
