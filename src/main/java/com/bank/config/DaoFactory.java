package com.bank.config;

import com.bank.dao.AccountDao;
import com.bank.dao.CustomerDao;
import com.bank.dao.TransactionDao;
import com.bank.dao.mongo.MongoAccountDao;
import com.bank.dao.mongo.MongoCustomerDao;
import com.bank.dao.mongo.MongoTransactionDao;
import com.bank.dao.postgres.PostgresAccountDao;
import com.bank.dao.postgres.PostgresCustomerDao;
import com.bank.dao.postgres.PostgresTransactionDao;

/**
 * The single seam between the rest of the application and the two
 * concrete persistence implementations. The service layer, presentation
 * layer, and business rules never import a com.bank.dao.postgres or
 * com.bank.dao.mongo class directly - they only ever see the DAO
 * interfaces returned here, so switching {@code db.type} in
 * application.properties is the only change needed to swap databases.
 */
public final class DaoFactory {

    private final DatabaseType databaseType;

    public DaoFactory() {
        this(DatabaseConfig.getInstance().getDatabaseType());
    }

    public DaoFactory(DatabaseType databaseType) {
        this.databaseType = databaseType;
    }

    public CustomerDao getCustomerDao() {
        return switch (databaseType) {
            case POSTGRES -> new PostgresCustomerDao();
            case MONGO -> new MongoCustomerDao();
        };
    }

    public AccountDao getAccountDao() {
        return switch (databaseType) {
            case POSTGRES -> new PostgresAccountDao();
            case MONGO -> new MongoAccountDao();
        };
    }

    public TransactionDao getTransactionDao() {
        return switch (databaseType) {
            case POSTGRES -> new PostgresTransactionDao();
            case MONGO -> new MongoTransactionDao();
        };
    }

    public DatabaseType getDatabaseType() {
        return databaseType;
    }
}
