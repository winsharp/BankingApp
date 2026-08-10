package com.bank.dao.postgres;

import com.bank.config.DatabaseConfig;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Produces JDBC connections to PostgreSQL using the values from
 * {@link DatabaseConfig}. A new connection is opened per request; the
 * DAOs are responsible for closing them (try-with-resources), which is
 * simple and adequate for a console application's request volume. A
 * connection pool (e.g. HikariCP) would be a natural enhancement.
 */
public final class PostgresConnectionManager {

    static {
        try {
            Class.forName("org.postgresql.Driver");
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("PostgreSQL JDBC driver not found on classpath", e);
        }
    }

    private PostgresConnectionManager() {
    }

    public static Connection getConnection() throws SQLException {
        DatabaseConfig config = DatabaseConfig.getInstance();
        return DriverManager.getConnection(
                config.getPostgresUrl(),
                config.getPostgresUser(),
                config.getPostgresPassword());
    }
}
