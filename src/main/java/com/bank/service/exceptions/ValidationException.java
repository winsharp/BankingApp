package com.bank.service.exceptions;

/** Thrown when user-supplied input fails business validation rules. */
public class ValidationException extends Exception {
    public ValidationException(String message) {
        super(message);
    }
}
