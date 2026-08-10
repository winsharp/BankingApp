package com.bank.service.exceptions;

/** Thrown when an operation references an account id that does not exist. */
public class AccountNotFoundException extends Exception {
    public AccountNotFoundException(String message) {
        super(message);
    }
}
