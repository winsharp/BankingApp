package com.bank.service;

import com.bank.dao.fake.FakeAccountDao;
import com.bank.model.Account;
import com.bank.model.AccountType;
import com.bank.model.Customer;
import com.bank.service.exceptions.InvalidAccountStatusException;
import com.bank.service.exceptions.UnauthorizedAccessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AccountServiceTest {

    private AccountService accountService;
    private Customer owner;
    private Customer otherCustomer;

    @BeforeEach
    void setUp() {
        accountService = new AccountService(new FakeAccountDao());
        owner = new Customer("owner", "hash", "Owner Person", "owner@example.com");
        owner.setId("1");
        otherCustomer = new Customer("intruder", "hash", "Intruder Person", "intruder@example.com");
        otherCustomer.setId("2");
    }

    @Test
    void openAccountStartsWithGivenBalanceAndActiveStatus() throws Exception {
        Account account = accountService.openAccount(owner, AccountType.CHECKING, new BigDecimal("100.00"));

        assertNotNull(account.getId());
        assertEquals(new BigDecimal("100.00"), account.getBalance());
        assertTrue(account.isActive());
    }

    @Test
    void openAccountDefaultsBalanceToZeroWhenNoneGiven() throws Exception {
        Account account = accountService.openAccount(owner, AccountType.SAVINGS, null);

        assertEquals(BigDecimal.ZERO, account.getBalance());
    }

    @Test
    void getAccountsForCustomerOnlyReturnsThatCustomersAccounts() throws Exception {
        accountService.openAccount(owner, AccountType.CHECKING, BigDecimal.ZERO);
        accountService.openAccount(otherCustomer, AccountType.SAVINGS, BigDecimal.ZERO);

        List<Account> ownerAccounts = accountService.getAccountsForCustomer(owner);

        assertEquals(1, ownerAccounts.size());
        assertEquals(owner.getId(), ownerAccounts.get(0).getCustomerId());
    }

    @Test
    void getOwnedAccountRejectsAccessByNonOwner() throws Exception {
        Account account = accountService.openAccount(owner, AccountType.CHECKING, BigDecimal.ZERO);

        assertThrows(UnauthorizedAccessException.class, () ->
                accountService.getOwnedAccount(otherCustomer, account.getId()));
    }

    @Test
    void closeAccountSucceedsWhenBalanceIsZero() throws Exception {
        Account account = accountService.openAccount(owner, AccountType.CHECKING, BigDecimal.ZERO);

        accountService.closeAccount(owner, account.getId());

        Account reloaded = accountService.getAccount(account.getId());
        assertFalse(reloaded.isActive());
    }

    @Test
    void closeAccountRejectsNonZeroBalance() throws Exception {
        Account account = accountService.openAccount(owner, AccountType.CHECKING, new BigDecimal("50.00"));

        assertThrows(InvalidAccountStatusException.class, () ->
                accountService.closeAccount(owner, account.getId()));
    }

    @Test
    void closeAccountRejectsAlreadyClosedAccount() throws Exception {
        Account account = accountService.openAccount(owner, AccountType.CHECKING, BigDecimal.ZERO);
        accountService.closeAccount(owner, account.getId());

        assertThrows(InvalidAccountStatusException.class, () ->
                accountService.closeAccount(owner, account.getId()));
    }
}
