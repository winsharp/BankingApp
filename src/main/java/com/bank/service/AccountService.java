package com.bank.service;

import com.bank.dao.AccountDao;
import com.bank.dao.DaoException;
import com.bank.model.Account;
import com.bank.model.AccountStatus;
import com.bank.model.AccountType;
import com.bank.model.Customer;
import com.bank.service.exceptions.AccountNotFoundException;
import com.bank.service.exceptions.InvalidAccountStatusException;
import com.bank.service.exceptions.UnauthorizedAccessException;

import java.math.BigDecimal;
import java.util.List;

/**
 * Account opening, lookup, ownership enforcement, and closure (US-05..US-09).
 */
public class AccountService {

    private final AccountDao accountDao;

    public AccountService(AccountDao accountDao) {
        this.accountDao = accountDao;
    }

    public Account openAccount(Customer owner, AccountType type, BigDecimal openingDeposit)
            throws DaoException {

        if (openingDeposit == null) {
            openingDeposit = BigDecimal.ZERO;
        }
        if (openingDeposit.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Opening deposit cannot be negative");
        }
        Account account = new Account(owner.getId(), type, openingDeposit);
        return accountDao.create(account);
    }

    public List<Account> getAccountsForCustomer(Customer customer) throws DaoException {
        return accountDao.findByCustomerId(customer.getId());
    }

    public Account getAccount(String accountId) throws AccountNotFoundException, DaoException {
        return accountDao.findById(accountId)
                .orElseThrow(() -> new AccountNotFoundException("No account found with id " + accountId));
    }

    /**
     * Loads an account and verifies the given customer owns it. Every
     * service-layer operation that touches a specific account should route
     * through this method rather than calling the DAO directly, so
     * ownership is never accidentally skipped (US-23).
     */
    public Account getOwnedAccount(Customer customer, String accountId)
            throws AccountNotFoundException, UnauthorizedAccessException, DaoException {

        Account account = getAccount(accountId);
        if (!account.getCustomerId().equals(customer.getId())) {
            throw new UnauthorizedAccessException("Account " + accountId + " does not belong to this customer");
        }
        return account;
    }

    public void closeAccount(Customer customer, String accountId)
            throws AccountNotFoundException, UnauthorizedAccessException,
            InvalidAccountStatusException, DaoException {

        Account account = getOwnedAccount(customer, accountId);

        if (!account.isActive()) {
            throw new InvalidAccountStatusException("Account " + accountId + " is already closed");
        }
        if (account.getBalance().compareTo(BigDecimal.ZERO) != 0) {
            throw new InvalidAccountStatusException(
                    "Account must have a zero balance before it can be closed (current balance: "
                            + account.getBalance() + ")");
        }

        account.setStatus(AccountStatus.CLOSED);
        accountDao.update(account);
    }
}
