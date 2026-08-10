package com.bank.dao.fake;

import com.bank.dao.CustomerDao;
import com.bank.dao.DaoException;
import com.bank.model.Customer;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * In-memory {@link CustomerDao} used by service-layer unit tests so those
 * tests can run without a live PostgreSQL or MongoDB instance (per the
 * project's requirement that the service layer be testable without a
 * production database).
 */
public class FakeCustomerDao implements CustomerDao {

    private final Map<String, Customer> storage = new LinkedHashMap<>();
    private final AtomicInteger idSequence = new AtomicInteger(1);

    @Override
    public Customer create(Customer customer) {
        String id = String.valueOf(idSequence.getAndIncrement());
        customer.setId(id);
        customer.setCreatedAt(LocalDateTime.now());
        storage.put(id, copyOf(customer));
        return customer;
    }

    @Override
    public Optional<Customer> findById(String id) {
        Customer stored = storage.get(id);
        return Optional.ofNullable(stored == null ? null : copyOf(stored));
    }

    @Override
    public Optional<Customer> findByUsername(String username) {
        return storage.values().stream()
                .filter(c -> c.getUsername().equals(username))
                .findFirst()
                .map(this::copyOf);
    }

    @Override
    public boolean existsByUsername(String username) {
        return findByUsername(username).isPresent();
    }

    @Override
    public void update(Customer customer) throws DaoException {
        if (!storage.containsKey(customer.getId())) {
            throw new DaoException("No customer found with id " + customer.getId());
        }
        storage.put(customer.getId(), copyOf(customer));
    }

    /**
     * Returns a fresh Customer instance with the same field values, so that
     * mutating an object returned by find*() can never silently change
     * what's stored until update() is explicitly called - matching how a
     * real JDBC/Mongo DAO behaves (it always builds a new object from the
     * row/document it reads).
     */
    private Customer copyOf(Customer source) {
        return new Customer(source.getId(), source.getUsername(), source.getPasswordHash(),
                source.getFullName(), source.getEmail(), source.getCreatedAt());
    }
}
