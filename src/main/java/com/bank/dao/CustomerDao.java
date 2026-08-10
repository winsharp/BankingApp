package com.bank.dao;

import com.bank.model.Customer;

import java.util.Optional;

/**
 * Database-agnostic contract for customer persistence.
 * Implemented identically in spirit by both the PostgreSQL and MongoDB
 * data access layers so the service layer never knows which is active.
 */
public interface CustomerDao {

    /**
     * Persists a new customer and returns the same instance with its
     * generated id populated.
     */
    Customer create(Customer customer) throws DaoException;

    Optional<Customer> findById(String id) throws DaoException;

    Optional<Customer> findByUsername(String username) throws DaoException;

    boolean existsByUsername(String username) throws DaoException;

    void update(Customer customer) throws DaoException;
}
