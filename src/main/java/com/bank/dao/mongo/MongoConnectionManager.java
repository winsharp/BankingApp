package com.bank.dao.mongo;

import com.bank.config.DatabaseConfig;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoDatabase;

/**
 * Holds a single shared {@link MongoClient} for the application's lifetime
 * (the driver manages its own internal connection pool, unlike JDBC).
 *
 * TODO (Mongo phase): call {@link #close()} from Main on shutdown.
 */
public final class MongoConnectionManager {

    private static volatile MongoClient client;

    private MongoConnectionManager() {
    }

    public static synchronized MongoDatabase getDatabase() {
        DatabaseConfig config = DatabaseConfig.getInstance();
        if (client == null) {
            client = MongoClients.create(config.getMongoUri());
        }
        return client.getDatabase(config.getMongoDatabase());
    }

    public static synchronized void close() {
        if (client != null) {
            client.close();
            client = null;
        }
    }
}
