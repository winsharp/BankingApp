package com.bank.config;

public enum DatabaseType {
    POSTGRES,
    MONGO;

    public static DatabaseType fromString(String value) {
        if (value == null) {
            throw new IllegalArgumentException("db.type must be set in application.properties");
        }
        switch (value.trim().toLowerCase()) {
            case "postgres":
            case "postgresql":
                return POSTGRES;
            case "mongo":
            case "mongodb":
                return MONGO;
            default:
                throw new IllegalArgumentException("Unknown db.type: " + value +
                        " (expected 'postgres' or 'mongo')");
        }
    }
}
