package com.office.supplies.db;

/* REST flow: общий контракт соединений, который REST-конфигурация использует при bootstrap схемы/seed; Hibernate-запросы идут через SessionFactory. */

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
