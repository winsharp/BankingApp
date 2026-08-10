package com.bank.service.exceptions;

/**
 * Thrown when an operation is not valid for an account's current status
 * (e.g. depositing into a closed account, or closing an account that
 * still holds a balance).
 */
public class InvalidAccountStatusException extends Exception {
    public InvalidAccountStatusException(String message) {
        super(message);
    }
}
