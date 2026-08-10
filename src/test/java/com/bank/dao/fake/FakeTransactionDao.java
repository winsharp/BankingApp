package com.bank.dao.fake;

import com.bank.model.Transaction;
import com.bank.model.TransactionType;
import com.bank.dao.TransactionDao;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public class FakeTransactionDao implements TransactionDao {

    private final List<Transaction> storage = new ArrayList<>();
    private final AtomicInteger idSequence = new AtomicInteger(1);

    @Override
    public Transaction create(Transaction transaction) {
        transaction.setId(String.valueOf(idSequence.getAndIncrement()));
        if (transaction.getTimestamp() == null) {
            transaction.setTimestamp(LocalDateTime.now());
        }
        storage.add(copyOf(transaction));
        return transaction;
    }

    @Override
    public List<Transaction> findByAccountId(String accountId) {
        return findByAccountId(accountId, null, null, null);
    }

    @Override
    public List<Transaction> findByAccountId(String accountId, TransactionType type,
                                              LocalDateTime from, LocalDateTime to) {
        List<Transaction> results = new ArrayList<>();
        for (Transaction t : storage) {
            if (!t.getAccountId().equals(accountId)) continue;
            if (type != null && t.getType() != type) continue;
            if (from != null && t.getTimestamp().isBefore(from)) continue;
            if (to != null && t.getTimestamp().isAfter(to)) continue;
            results.add(copyOf(t));
        }
        results.sort((a, b) -> b.getTimestamp().compareTo(a.getTimestamp()));
        return results;
    }

    /**
     * Returns a fresh Transaction instance with the same field values, so
     * a caller mutating a returned object can never silently change what's
     * stored - matching how a real JDBC/Mongo DAO behaves.
     */
    private Transaction copyOf(Transaction source) {
        return new Transaction(source.getId(), source.getAccountId(), source.getRelatedAccountId(),
                source.getType(), source.getAmount(), source.getResultingBalance(),
                source.getTimestamp(), source.getDescription());
    }
}
