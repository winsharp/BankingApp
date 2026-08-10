package com.bank;

import com.bank.config.DaoFactory;
import com.bank.config.DatabaseType;
import com.bank.dao.mongo.MongoConnectionManager;
import com.bank.presentation.ConsoleApp;
import com.bank.service.AccountService;
import com.bank.service.AuthService;
import com.bank.service.TransactionService;

import java.util.Scanner;

/**
 * Application entry point. This is the only class that wires the layers
 * together: it asks {@link DaoFactory} for DAOs (whose concrete type is
 * decided purely by application.properties' {@code db.type}), builds the
 * service layer on top of those DAO interfaces, and hands control to the
 * console presentation layer. No other class needs to know which database
 * is active.
 */
public class Main {

    public static void main(String[] args) {
        DaoFactory daoFactory = new DaoFactory();
        System.out.println("Using database backend: " + daoFactory.getDatabaseType());

        AuthService authService = new AuthService(daoFactory.getCustomerDao());
        AccountService accountService = new AccountService(daoFactory.getAccountDao());
        TransactionService transactionService = new TransactionService(
                daoFactory.getAccountDao(), daoFactory.getTransactionDao(), accountService);

        try (Scanner scanner = new Scanner(System.in)) {
            ConsoleApp app = new ConsoleApp(authService, accountService, transactionService, scanner);
            app.run();
        } finally {
            if (daoFactory.getDatabaseType() == DatabaseType.MONGO) {
                MongoConnectionManager.close();
            }
        }
    }
}

