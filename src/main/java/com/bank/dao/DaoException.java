package com.bank.dao;

/**
 * Wraps any underlying database-specific failure (SQLException, MongoException, ...)
 * so that the service layer only ever deals with one checked exception type and
 * never depends on JDBC or the Mongo driver directly.
 */
public class DaoException extends Exception {

    public DaoException(String message) {
        super(message);
    }

    public DaoException(String message, Throwable cause) {
        super(message, cause);
    }
}
