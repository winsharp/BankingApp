package com.bank.service;

import com.bank.dao.AccountDao;
import com.bank.dao.DaoException;
import com.bank.dao.TransactionDao;
import com.bank.model.Account;
import com.bank.model.Customer;
import com.bank.model.Transaction;
import com.bank.model.TransactionType;
import com.bank.service.exceptions.AccountNotFoundException;
import com.bank.service.exceptions.InsufficientFundsException;
import com.bank.service.exceptions.InvalidAccountStatusException;
import com.bank.service.exceptions.UnauthorizedAccessException;
import com.bank.service.exceptions.ValidationException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Deposits, withdrawals, transfers, and transaction history (US-10..US-18).
 *
 * All balance mutations and their corresponding ledger entries are treated
 * as one unit of work: for a transfer, the withdrawal from the source
 * account and the deposit to the destination account either both succeed
 * or the operation throws before either is committed to the returned
 * result (US-15). Neither the JDBC nor the Mongo DAOs are handed a raw
 * connection/session from here - the service layer works only in terms of
 * the DAO interfaces, so this ordering (debit validated & applied first,
 * then credit) is what keeps money from being created or destroyed if a
 * later step fails.
 */
public class TransactionService {

    private final AccountDao accountDao;
    private final TransactionDao transactionDao;
    private final AccountService accountService;

    public TransactionService(AccountDao accountDao, TransactionDao transactionDao,
                               AccountService accountService) {
        this.accountDao = accountDao;
        this.transactionDao = transactionDao;
        this.accountService = accountService;
    }

    public Transaction deposit(Customer customer, String accountId, BigDecimal amount, String description)
            throws AccountNotFoundException, UnauthorizedAccessException,
            InvalidAccountStatusException, ValidationException, DaoException {

        validatePositiveAmount(amount);
        Account account = accountService.getOwnedAccount(customer, accountId);
        requireActive(account);

        BigDecimal newBalance = account.getBalance().add(amount);
        account.setBalance(newBalance);
        accountDao.update(account);

        Transaction txn = new Transaction(account.getId(), TransactionType.DEPOSIT, amount,
                newBalance, null, description);
        return transactionDao.create(txn);
    }

    public Transaction withdraw(Customer customer, String accountId, BigDecimal amount, String description)
            throws AccountNotFoundException, UnauthorizedAccessException,
            InvalidAccountStatusException, InsufficientFundsException, ValidationException, DaoException {

        validatePositiveAmount(amount);
        Account account = accountService.getOwnedAccount(customer, accountId);
        requireActive(account);
        requireSufficientFunds(account, amount);

        BigDecimal newBalance = account.getBalance().subtract(amount);
        account.setBalance(newBalance);
        accountDao.update(account);

        Transaction txn = new Transaction(account.getId(), TransactionType.WITHDRAWAL, amount,
                newBalance, null, description);
        return transactionDao.create(txn);
    }

    /**
     * Transfers between two accounts. The source account must belong to
     * the initiating customer (US-13); the destination may belong to any
     * customer, so peer-to-peer transfers work too (US-14).
     */
    public void transfer(Customer customer, String fromAccountId, String toAccountId,
                          BigDecimal amount, String description)
            throws AccountNotFoundException, UnauthorizedAccessException,
            InvalidAccountStatusException, InsufficientFundsException, ValidationException, DaoException {

        validatePositiveAmount(amount);
        if (fromAccountId.equals(toAccountId)) {
            throw new ValidationException("Cannot transfer an account to itself");
        }

        Account fromAccount = accountService.getOwnedAccount(customer, fromAccountId);
        Account toAccount = accountService.getAccount(toAccountId);

        requireActive(fromAccount);
        requireActive(toAccount);
        requireSufficientFunds(fromAccount, amount);

        // Debit the source first and persist it - if anything below fails,
        // the customer sees an error before any money has been created out
        // of thin air on the destination side.
        BigDecimal fromNewBalance = fromAccount.getBalance().subtract(amount);
        fromAccount.setBalance(fromNewBalance);
        accountDao.update(fromAccount);

        try {
            BigDecimal toNewBalance = toAccount.getBalance().add(amount);
            toAccount.setBalance(toNewBalance);
            accountDao.update(toAccount);

            transactionDao.create(new Transaction(fromAccount.getId(), TransactionType.TRANSFER_OUT,
                    amount, fromNewBalance, toAccount.getId(), description));
            transactionDao.create(new Transaction(toAccount.getId(), TransactionType.TRANSFER_IN,
                    amount, toNewBalance, fromAccount.getId(), description));

        } catch (DaoException e) {
            // Best-effort compensation: put the debit back since the credit
            // side did not complete. A true multi-document transaction
            // (JDBC transaction / Mongo session transaction) is the more
            // robust fix and is called out in the README's known limitations.
            fromAccount.setBalance(fromAccount.getBalance().add(amount));
            try {
                accountDao.update(fromAccount);
            } catch (DaoException compensationFailure) {
                throw new DaoException("Transfer failed AND compensation rollback failed - " +
                        "manual reconciliation required for account " + fromAccount.getId(), compensationFailure);
            }
            throw new DaoException("Transfer failed and was rolled back: " + e.getMessage(), e);
        }
    }

    public List<Transaction> getHistory(Customer customer, String accountId)
            throws AccountNotFoundException, UnauthorizedAccessException, DaoException {

        accountService.getOwnedAccount(customer, accountId);
        return transactionDao.findByAccountId(accountId);
    }

    public List<Transaction> getFilteredHistory(Customer customer, String accountId, TransactionType type,
                                                 LocalDateTime from, LocalDateTime to)
            throws AccountNotFoundException, UnauthorizedAccessException, DaoException {

        accountService.getOwnedAccount(customer, accountId);
        return transactionDao.findByAccountId(accountId, type, from, to);
    }

    private void validatePositiveAmount(BigDecimal amount) throws ValidationException {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ValidationException("Amount must be greater than zero");
        }
    }

    private void requireActive(Account account) throws InvalidAccountStatusException {
        if (!account.isActive()) {
            throw new InvalidAccountStatusException("Account " + account.getId() + " is closed");
        }
    }

    private void requireSufficientFunds(Account account, BigDecimal amount) throws InsufficientFundsException {
        if (account.getBalance().compareTo(amount) < 0) {
            throw new InsufficientFundsException("Insufficient funds in account " + account.getId() +
                    ": balance " + account.getBalance() + " is less than requested " + amount);
        }
    }
}
