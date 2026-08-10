package com.bank.config;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * Loads database configuration from {@code application.properties} on the
 * classpath. Local overrides can live in an untracked
 * {@code application-local.properties} (see .gitignore) so that real
 * credentials never get committed.
 *
 * Load order (later wins): application.properties -> application-local.properties
 * -> environment variables (DB_TYPE, DB_HOST, DB_PORT, DB_NAME, DB_USER, DB_PASSWORD,
 * MONGO_URI).
 */
public final class DatabaseConfig {

    private static final DatabaseConfig INSTANCE = new DatabaseConfig();

    private final Properties props = new Properties();

    private DatabaseConfig() {
        loadFromClasspath("application.properties", true);
        loadFromClasspath("application-local.properties", false);
        applyEnvironmentOverrides();
    }

    public static DatabaseConfig getInstance() {
        return INSTANCE;
    }

    private void loadFromClasspath(String fileName, boolean required) {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(fileName)) {
            if (in == null) {
                if (required) {
                    throw new IllegalStateException("Missing required config file: " + fileName);
                }
                return;
            }
            props.load(in);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load config file: " + fileName, e);
        }
    }

    private void applyEnvironmentOverrides() {
        overrideIfPresent("DB_TYPE", "db.type");
        overrideIfPresent("DB_HOST", "postgres.host");
        overrideIfPresent("DB_PORT", "postgres.port");
        overrideIfPresent("DB_NAME", "postgres.database");
        overrideIfPresent("DB_USER", "postgres.user");
        overrideIfPresent("DB_PASSWORD", "postgres.password");
        overrideIfPresent("MONGO_URI", "mongo.uri");
        overrideIfPresent("MONGO_DATABASE", "mongo.database");
    }

    private void overrideIfPresent(String envVar, String propKey) {
        String value = System.getenv(envVar);
        if (value != null && !value.isBlank()) {
            props.setProperty(propKey, value);
        }
    }

    public DatabaseType getDatabaseType() {
        return DatabaseType.fromString(props.getProperty("db.type"));
    }

    public String getPostgresUrl() {
        return "jdbc:postgresql://" + get("postgres.host") + ":" + get("postgres.port") +
                "/" + get("postgres.database");
    }

    public String getPostgresUser() {
        return get("postgres.user");
    }

    public String getPostgresPassword() {
        return get("postgres.password");
    }

    public String getMongoUri() {
        return get("mongo.uri");
    }

    public String getMongoDatabase() {
        return get("mongo.database");
    }

    private String get(String key) {
        String value = props.getProperty(key);
        if (value == null) {
            throw new IllegalStateException("Missing config value: " + key);
        }
        return value;
    }
}
