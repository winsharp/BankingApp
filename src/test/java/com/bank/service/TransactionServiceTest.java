package com.bank.service;

import com.bank.dao.fake.FakeAccountDao;
import com.bank.dao.fake.FakeTransactionDao;
import com.bank.model.Account;
import com.bank.model.AccountType;
import com.bank.model.Customer;
import com.bank.model.Transaction;
import com.bank.model.TransactionType;
import com.bank.service.exceptions.InsufficientFundsException;
import com.bank.service.exceptions.InvalidAccountStatusException;
import com.bank.service.exceptions.UnauthorizedAccessException;
import com.bank.service.exceptions.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TransactionServiceTest {

    private FakeAccountDao accountDao;
    private AccountService accountService;
    private TransactionService transactionService;

    private Customer alice;
    private Customer bob;

    @BeforeEach
    void setUp() {
        accountDao = new FakeAccountDao();
        accountService = new AccountService(accountDao);
        transactionService = new TransactionService(accountDao, new FakeTransactionDao(), accountService);

        alice = new Customer("alice", "hash", "Alice A", "alice@example.com");
        alice.setId("1");
        bob = new Customer("bob", "hash", "Bob B", "bob@example.com");
        bob.setId("2");
    }

    @Test
    void depositIncreasesBalanceAndRecordsTransaction() throws Exception {
        Account account = accountService.openAccount(alice, AccountType.CHECKING, new BigDecimal("100.00"));

        Transaction txn = transactionService.deposit(alice, account.getId(), new BigDecimal("50.00"), "paycheck");

        assertEquals(new BigDecimal("150.00"), txn.getResultingBalance());
        assertEquals(TransactionType.DEPOSIT, txn.getType());
    }

    @Test
    void depositRejectsNegativeOrZeroAmount() throws Exception {
        Account account = accountService.openAccount(alice, AccountType.CHECKING, new BigDecimal("100.00"));

        assertThrows(ValidationException.class, () ->
                transactionService.deposit(alice, account.getId(), new BigDecimal("0.00"), null));
        assertThrows(ValidationException.class, () ->
                transactionService.deposit(alice, account.getId(), new BigDecimal("-5.00"), null));
    }

    @Test
    void withdrawDecreasesBalance() throws Exception {
        Account account = accountService.openAccount(alice, AccountType.CHECKING, new BigDecimal("100.00"));

        Transaction txn = transactionService.withdraw(alice, account.getId(), new BigDecimal("40.00"), null);

        assertEquals(new BigDecimal("60.00"), txn.getResultingBalance());
    }

    @Test
    void withdrawPreventsOverdraft() throws Exception {
        Account account = accountService.openAccount(alice, AccountType.CHECKING, new BigDecimal("30.00"));

        assertThrows(InsufficientFundsException.class, () ->
                transactionService.withdraw(alice, account.getId(), new BigDecimal("30.01"), null));

        // balance must be unchanged after the rejected withdrawal
        Account reloaded = accountService.getAccount(account.getId());
        assertEquals(new BigDecimal("30.00"), reloaded.getBalance());
    }

    @Test
    void withdrawRejectsOnClosedAccount() throws Exception {
        Account account = accountService.openAccount(alice, AccountType.CHECKING, BigDecimal.ZERO);
        accountService.closeAccount(alice, account.getId());

        assertThrows(InvalidAccountStatusException.class, () ->
                transactionService.withdraw(alice, account.getId(), new BigDecimal("1.00"), null));
    }

    @Test
    void cannotOperateOnSomeoneElsesAccount() throws Exception {
        Account aliceAccount = accountService.openAccount(alice, AccountType.CHECKING, new BigDecimal("100.00"));

        assertThrows(UnauthorizedAccessException.class, () ->
                transactionService.withdraw(bob, aliceAccount.getId(), new BigDecimal("10.00"), null));
    }

    @Test
    void transferMovesMoneyBetweenAccountsAsOneOperation() throws Exception {
        Account aliceChecking = accountService.openAccount(alice, AccountType.CHECKING, new BigDecimal("100.00"));
        Account bobSavings = accountService.openAccount(bob, AccountType.SAVINGS, new BigDecimal("20.00"));

        transactionService.transfer(alice, aliceChecking.getId(), bobSavings.getId(), new BigDecimal("30.00"), "rent split");

        Account reloadedAlice = accountService.getAccount(aliceChecking.getId());
        Account reloadedBob = accountService.getAccount(bobSavings.getId());
        assertEquals(new BigDecimal("70.00"), reloadedAlice.getBalance());
        assertEquals(new BigDecimal("50.00"), reloadedBob.getBalance());
    }

    @Test
    void transferLeavesSourceBalanceUnchangedWhenAnUpdateFails() throws Exception {
        Account aliceChecking = accountService.openAccount(alice, AccountType.CHECKING, new BigDecimal("100.00"));
        Account bobSavings = accountService.openAccount(bob, AccountType.SAVINGS, new BigDecimal("20.00"));

        // Force the very next accountDao.update() call (the debit on the
        // source account) to fail, simulating a database error mid-transfer.
        accountDao.failNextUpdate = true;

        assertThrows(com.bank.dao.DaoException.class, () ->
                transactionService.transfer(alice, aliceChecking.getId(), bobSavings.getId(),
                        new BigDecimal("30.00"), null));

        Account reloadedAlice = accountService.getAccount(aliceChecking.getId());
        Account reloadedBob = accountService.getAccount(bobSavings.getId());
        assertEquals(new BigDecimal("100.00"), reloadedAlice.getBalance(),
                "a failed update must not leave the source account debited");
        assertEquals(new BigDecimal("20.00"), reloadedBob.getBalance(),
                "the destination account must not be credited if the transfer did not complete");
    }

    @Test
    void transferCompensatesSourceAccountWhenCreditSideFails() throws Exception {
        Account aliceChecking = accountService.openAccount(alice, AccountType.CHECKING, new BigDecimal("100.00"));
        Account bobSavings = accountService.openAccount(bob, AccountType.SAVINGS, new BigDecimal("20.00"));

        // Two account updates happen during a successful transfer: the debit
        // on the source, then the credit on the destination. Fail the 2nd.
        accountDao.failOnUpdateCallNumber = 2;

        assertThrows(com.bank.dao.DaoException.class, () ->
                transactionService.transfer(alice, aliceChecking.getId(), bobSavings.getId(),
                        new BigDecimal("30.00"), null));

        Account reloadedAlice = accountService.getAccount(aliceChecking.getId());
        Account reloadedBob = accountService.getAccount(bobSavings.getId());
        assertEquals(new BigDecimal("100.00"), reloadedAlice.getBalance(),
                "source balance must be restored (compensated) after the credit side fails");
        assertEquals(new BigDecimal("20.00"), reloadedBob.getBalance());
    }

    @Test
    void transferRejectsInsufficientFunds() throws Exception {
        Account aliceChecking = accountService.openAccount(alice, AccountType.CHECKING, new BigDecimal("10.00"));
        Account bobSavings = accountService.openAccount(bob, AccountType.SAVINGS, BigDecimal.ZERO);

        assertThrows(InsufficientFundsException.class, () ->
                transactionService.transfer(alice, aliceChecking.getId(), bobSavings.getId(), new BigDecimal("50.00"), null));
    }

    @Test
    void transferRejectsSameAccountAsSourceAndDestination() throws Exception {
        Account account = accountService.openAccount(alice, AccountType.CHECKING, new BigDecimal("50.00"));

        assertThrows(ValidationException.class, () ->
                transactionService.transfer(alice, account.getId(), account.getId(), new BigDecimal("10.00"), null));
    }

    @Test
    void historyCanBeFilteredByType() throws Exception {
        Account account = accountService.openAccount(alice, AccountType.CHECKING, new BigDecimal("100.00"));
        transactionService.deposit(alice, account.getId(), new BigDecimal("20.00"), null);
        transactionService.withdraw(alice, account.getId(), new BigDecimal("5.00"), null);

        List<Transaction> deposits = transactionService.getFilteredHistory(
                alice, account.getId(), TransactionType.DEPOSIT, null, null);

        assertEquals(1, deposits.size());
        assertEquals(TransactionType.DEPOSIT, deposits.get(0).getType());
    }
}
