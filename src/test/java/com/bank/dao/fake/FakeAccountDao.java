package com.bank.dao.fake;

import com.bank.dao.AccountDao;
import com.bank.dao.DaoException;
import com.bank.model.Account;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

public class FakeAccountDao implements AccountDao {

    private final Map<String, Account> storage = new LinkedHashMap<>();
    private final AtomicInteger idSequence = new AtomicInteger(1);

    /** Test hook: force the next update() call to fail, to exercise rollback paths. */
    public boolean failNextUpdate = false;

    /** Test hook: force the Nth update() call (1-indexed) to fail; 0 disables this. */
    public int failOnUpdateCallNumber = 0;
    private int updateCallCount = 0;

    @Override
    public Account create(Account account) {
        String id = String.valueOf(idSequence.getAndIncrement());
        account.setId(id);
        account.setCreatedAt(LocalDateTime.now());
        storage.put(id, copyOf(account));
        return account;
    }

    @Override
    public Optional<Account> findById(String id) {
        Account stored = storage.get(id);
        return Optional.ofNullable(stored == null ? null : copyOf(stored));
    }

    @Override
    public List<Account> findByCustomerId(String customerId) {
        List<Account> results = new ArrayList<>();
        for (Account a : storage.values()) {
            if (a.getCustomerId().equals(customerId)) {
                results.add(copyOf(a));
            }
        }
        return results;
    }

    @Override
    public void update(Account account) throws DaoException {
        updateCallCount++;
        if (failNextUpdate) {
            failNextUpdate = false;
            throw new DaoException("Simulated database failure");
        }
        if (failOnUpdateCallNumber > 0 && updateCallCount == failOnUpdateCallNumber) {
            throw new DaoException("Simulated database failure on update #" + updateCallCount);
        }
        if (!storage.containsKey(account.getId())) {
            throw new DaoException("No account found with id " + account.getId());
        }
        storage.put(account.getId(), copyOf(account));
    }

    /**
     * Returns a fresh Account instance with the same field values.
     *
     * This matters: a real JDBC/Mongo DAO always builds a brand-new object
     * from a ResultSet/Document, so mutating the object the service layer
     * got back from findById() can never silently change what's stored
     * until update() is explicitly called. Without this copy, this fake
     * would let the service layer's in-place setters (e.g. during a
     * transfer) mutate the "persisted" data before update() ever runs -
     * which would make failure/rollback tests pass or fail for the wrong
     * reasons.
     */
    private Account copyOf(Account source) {
        return new Account(source.getId(), source.getCustomerId(), source.getType(),
                source.getBalance(), source.getStatus(), source.getCreatedAt());
    }
}
