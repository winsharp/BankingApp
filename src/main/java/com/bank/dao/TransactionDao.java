package com.bank.dao;

import com.bank.model.Transaction;
import com.bank.model.TransactionType;

import java.time.LocalDateTime;
import java.util.List;

public interface TransactionDao {

    Transaction create(Transaction transaction) throws DaoException;

    List<Transaction> findByAccountId(String accountId) throws DaoException;

    /**
     * Filters an account's history. Any of the filter parameters may be
     * null, in which case that filter is not applied.
     */
    List<Transaction> findByAccountId(String accountId, TransactionType type,
                                       LocalDateTime from, LocalDateTime to) throws DaoException;
}
