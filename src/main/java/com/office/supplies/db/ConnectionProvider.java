package com.office.supplies.db;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Абстракция над источником соединений: приложение не зависит от конкретного пула.
 */
public interface ConnectionProvider extends AutoCloseable {

    Connection getConnection() throws SQLException;

    @Override
    void close();
}
