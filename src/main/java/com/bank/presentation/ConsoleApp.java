package com.bank.presentation;

import com.bank.dao.DaoException;
import com.bank.model.Account;
import com.bank.model.AccountType;
import com.bank.model.Customer;
import com.bank.model.Transaction;
import com.bank.model.TransactionType;
import com.bank.service.AccountService;
import com.bank.service.AuthService;
import com.bank.service.TransactionService;
import com.bank.service.exceptions.AccountNotFoundException;
import com.bank.service.exceptions.AuthenticationException;
import com.bank.service.exceptions.DuplicateCustomerException;
import com.bank.service.exceptions.InsufficientFundsException;
import com.bank.service.exceptions.InvalidAccountStatusException;
import com.bank.service.exceptions.UnauthorizedAccessException;
import com.bank.service.exceptions.ValidationException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Scanner;

/**
 * All console-based user interaction (US-01..US-18 as seen by the user).
 * This class never touches a DAO or a database connection directly - it
 * only calls into the service layer and formats the results, per the
 * presentation-layer responsibilities in the project spec.
 */
public class ConsoleApp {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final AuthService authService;
    private final AccountService accountService;
    private final TransactionService transactionService;
    private final ConsoleInput input;

    private Customer currentCustomer;

    public ConsoleApp(AuthService authService, AccountService accountService,
                       TransactionService transactionService, Scanner scanner) {
        this.authService = authService;
        this.accountService = accountService;
        this.transactionService = transactionService;
        this.input = new ConsoleInput(scanner);
    }

    public void run() {
        System.out.println("========================================");
        System.out.println(" Welcome to the Console Banking App");
        System.out.println("========================================");

        while (true) {
            if (currentCustomer == null) {
                runWelcomeMenu();
            } else {
                runMainMenu();
            }
        }
    }

    // ------------------------------------------------------------------
    // Welcome / auth menu
    // ------------------------------------------------------------------

    private void runWelcomeMenu() {
        System.out.println("\n1) Register\n2) Login\n3) Exit");
        int choice = input.readMenuChoice("Choose an option: ", 1, 3);
        switch (choice) {
            case 1 -> handleRegister();
            case 2 -> handleLogin();
            case 3 -> exit();
        }
    }

    private void handleRegister() {
        System.out.println("\n-- Register --");
        String username = input.readNonEmptyLine("Username: ");
        String password = input.readNonEmptyLine("Password: ");
        String fullName = input.readNonEmptyLine("Full name: ");
        String email = input.readNonEmptyLine("Email: ");

        try {
            Customer customer = authService.register(username, password, fullName, email);
            System.out.println("Registration successful! You can now log in as '" + customer.getUsername() + "'.");
        } catch (ValidationException | DuplicateCustomerException e) {
            printError(e.getMessage());
        } catch (DaoException e) {
            printDbError(e);
        }
    }

    private void handleLogin() {
        System.out.println("\n-- Login --");
        String username = input.readNonEmptyLine("Username: ");
        String password = input.readNonEmptyLine("Password: ");

        try {
            currentCustomer = authService.login(username, password);
            System.out.println("Welcome back, " + currentCustomer.getFullName() + "!");
        } catch (AuthenticationException e) {
            printError(e.getMessage());
        } catch (DaoException e) {
            printDbError(e);
        }
    }

    // ------------------------------------------------------------------
    // Main menu (logged in)
    // ------------------------------------------------------------------

    private void runMainMenu() {
        System.out.println("\n-- Main Menu (" + currentCustomer.getUsername() + ") --");
        System.out.println("1) View my accounts");
        System.out.println("2) Open a new account");
        System.out.println("3) Deposit");
        System.out.println("4) Withdraw");
        System.out.println("5) Transfer");
        System.out.println("6) View transaction history");
        System.out.println("7) Close an account");
        System.out.println("8) Update my profile");
        System.out.println("9) Log out");
        int choice = input.readMenuChoice("Choose an option: ", 1, 9);

        try {
            switch (choice) {
                case 1 -> handleViewAccounts();
                case 2 -> handleOpenAccount();
                case 3 -> handleDeposit();
                case 4 -> handleWithdraw();
                case 5 -> handleTransfer();
                case 6 -> handleViewHistory();
                case 7 -> handleCloseAccount();
                case 8 -> handleUpdateProfile();
                case 9 -> handleLogout();
            }
        } catch (DaoException e) {
            printDbError(e);
        } catch (AccountNotFoundException | UnauthorizedAccessException | InvalidAccountStatusException
                 | InsufficientFundsException | ValidationException e) {
            printError(e.getMessage());
        }
    }

    private void handleViewAccounts() throws DaoException {
        List<Account> accounts = accountService.getAccountsForCustomer(currentCustomer);
        if (accounts.isEmpty()) {
            System.out.println("You have no accounts yet. Open one from the main menu.");
            return;
        }
        System.out.println("\n-- Your Accounts --");
        for (Account a : accounts) {
            System.out.printf("  [%s] %-8s balance=%-10s status=%s%n",
                    a.getId(), a.getType(), a.getBalance(), a.getStatus());
        }
    }

    private void handleOpenAccount() throws DaoException {
        System.out.println("\n-- Open a New Account --");
        System.out.println("1) Checking\n2) Savings");
        int typeChoice = input.readMenuChoice("Account type: ", 1, 2);
        AccountType type = typeChoice == 1 ? AccountType.CHECKING : AccountType.SAVINGS;

        String depositStr = input.readLine("Opening deposit (or press Enter for $0.00): ");
        BigDecimal deposit = depositStr.isBlank() ? BigDecimal.ZERO : parseAmountOrZero(depositStr);

        Account account = accountService.openAccount(currentCustomer, type, deposit);
        System.out.println("Account opened! Id=" + account.getId() + ", type=" + type + ", balance=" + account.getBalance());
    }

    private void handleDeposit() throws DaoException, AccountNotFoundException, UnauthorizedAccessException,
            InvalidAccountStatusException, ValidationException {

        String accountId = promptAccountId("Deposit into which account id? ");
        BigDecimal amount = input.readAmount("Deposit amount: $");
        String description = input.readLine("Description (optional): ");

        Transaction txn = transactionService.deposit(currentCustomer, accountId, amount,
                description.isBlank() ? null : description);
        System.out.println("Deposit successful. New balance: $" + txn.getResultingBalance());
    }

    private void handleWithdraw() throws DaoException, AccountNotFoundException, UnauthorizedAccessException,
            InvalidAccountStatusException, InsufficientFundsException, ValidationException {

        String accountId = promptAccountId("Withdraw from which account id? ");
        BigDecimal amount = input.readAmount("Withdrawal amount: $");
        String description = input.readLine("Description (optional): ");

        Transaction txn = transactionService.withdraw(currentCustomer, accountId, amount,
                description.isBlank() ? null : description);
        System.out.println("Withdrawal successful. New balance: $" + txn.getResultingBalance());
    }

    private void handleTransfer() throws DaoException, AccountNotFoundException, UnauthorizedAccessException,
            InvalidAccountStatusException, InsufficientFundsException, ValidationException {

        String fromId = promptAccountId("Transfer from which account id? ");
        String toId = input.readNonEmptyLine("Transfer to which account id? ");
        BigDecimal amount = input.readAmount("Transfer amount: $");
        String description = input.readLine("Description (optional): ");

        transactionService.transfer(currentCustomer, fromId, toId, amount,
                description.isBlank() ? null : description);
        System.out.println("Transfer of $" + amount + " completed successfully.");
    }

    private void handleViewHistory() throws DaoException, AccountNotFoundException, UnauthorizedAccessException {
        String accountId = promptAccountId("View history for which account id? ");

        System.out.println("Filter by type? 1) All  2) Deposits  3) Withdrawals  4) Transfers in  5) Transfers out");
        int typeChoice = input.readMenuChoice("Choice: ", 1, 5);
        TransactionType type = switch (typeChoice) {
            case 2 -> TransactionType.DEPOSIT;
            case 3 -> TransactionType.WITHDRAWAL;
            case 4 -> TransactionType.TRANSFER_IN;
            case 5 -> TransactionType.TRANSFER_OUT;
            default -> null;
        };

        LocalDateTime from = promptOptionalDate("Filter from date (yyyy-MM-dd, or Enter to skip): ");
        LocalDateTime to = promptOptionalDate("Filter to date (yyyy-MM-dd, or Enter to skip): ");
        if (to != null) {
            to = to.toLocalDate().atTime(23, 59, 59);
        }

        List<Transaction> history = transactionService.getFilteredHistory(currentCustomer, accountId, type, from, to);
        if (history.isEmpty()) {
            System.out.println("No matching transactions found.");
            return;
        }

        System.out.println("\n-- Transaction History for Account " + accountId + " --");
        for (Transaction t : history) {
            System.out.printf("  [%s] %-12s $%-10s balance-after=$%-10s %s%s%n",
                    t.getTimestamp().format(DATE_FMT), t.getType(), t.getAmount(), t.getResultingBalance(),
                    t.getDescription() != null ? "- " + t.getDescription() : "",
                    t.getRelatedAccountId() != null ? " (related account " + t.getRelatedAccountId() + ")" : "");
        }
    }

    private void handleCloseAccount() throws DaoException, AccountNotFoundException, UnauthorizedAccessException,
            InvalidAccountStatusException {

        String accountId = promptAccountId("Close which account id? ");
        accountService.closeAccount(currentCustomer, accountId);
        System.out.println("Account " + accountId + " has been closed.");
    }

    private void handleUpdateProfile() throws DaoException, ValidationException {
        System.out.println("\n-- Update Profile --");
        String fullName = input.readNonEmptyLine("Full name [" + currentCustomer.getFullName() + "]: ");
        String email = input.readNonEmptyLine("Email [" + currentCustomer.getEmail() + "]: ");

        authService.updateProfile(currentCustomer, fullName, email);
        System.out.println("Profile updated.");
    }

    private void handleLogout() {
        System.out.println("Goodbye, " + currentCustomer.getFullName() + "!");
        currentCustomer = null;
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private String promptAccountId(String prompt) throws DaoException {
        List<Account> accounts = accountService.getAccountsForCustomer(currentCustomer);
        if (!accounts.isEmpty()) {
            System.out.println("Your accounts: ");
            for (Account a : accounts) {
                System.out.printf("  [%s] %s balance=$%s status=%s%n", a.getId(), a.getType(), a.getBalance(), a.getStatus());
            }
        }
        return input.readNonEmptyLine(prompt);
    }

    private BigDecimal parseAmountOrZero(String raw) {
        try {
            return new BigDecimal(raw).setScale(2, java.math.RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            System.out.println("Invalid amount, defaulting to $0.00");
            return BigDecimal.ZERO;
        }
    }

    private LocalDateTime promptOptionalDate(String prompt) {
        while (true) {
            String raw = input.readLine(prompt);
            if (raw.isBlank()) {
                return null;
            }
            try {
                return LocalDate.parse(raw).atStartOfDay();
            } catch (DateTimeParseException e) {
                System.out.println("Please use format yyyy-MM-dd (e.g. 2026-01-31), or press Enter to skip.");
            }
        }
    }

    private void printError(String message) {
        System.out.println("Error: " + message);
    }

    private void printDbError(DaoException e) {
        System.out.println("A database error occurred. Please try again. (" + e.getMessage() + ")");
    }

    private void exit() {
        System.out.println("Thank you for banking with us. Goodbye!");
        System.exit(0);
    }
}
