package com.bank.service.exceptions;

/** Thrown when a customer attempts to act on an account they do not own. */
public class UnauthorizedAccessException extends Exception {
    public UnauthorizedAccessException(String message) {
        super(message);
    }
}
