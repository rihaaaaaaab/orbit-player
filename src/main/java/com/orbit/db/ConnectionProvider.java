package com.orbit.db;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * "Something that can give me a database connection".
 *
 * <p><b>Java concept:</b> a functional interface. The DAO depends on this tiny interface
 * instead of on {@link Database}, so tests can pass a lambda that connects to a test database:
 * {@code () -> DriverManager.getConnection(testUrl, user, password)}.
 */
@FunctionalInterface
public interface ConnectionProvider {

    Connection getConnection() throws SQLException;
}
