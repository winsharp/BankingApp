package com.bank.service.exceptions;

/** Thrown when a withdrawal or transfer would overdraw an account. */
public class InsufficientFundsException extends Exception {
    public InsufficientFundsException(String message) {
        super(message);
    }
}
