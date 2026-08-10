package com.bank.dao;

import com.bank.model.Account;

import java.util.List;
import java.util.Optional;

public interface AccountDao {

    Account create(Account account) throws DaoException;

    Optional<Account> findById(String id) throws DaoException;

    List<Account> findByCustomerId(String customerId) throws DaoException;

    /**
     * Persists the account's current balance and status. Implementations
     * must perform this atomically with respect to concurrent balance
     * updates on the same account (e.g. row locking in PostgreSQL,
     * findOneAndUpdate in MongoDB) so transfers cannot race.
     */
    void update(Account account) throws DaoException;
}
