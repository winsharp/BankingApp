package com.bank.service.exceptions;

/** Thrown on registration when the requested username is already taken. */
public class DuplicateCustomerException extends Exception {
    public DuplicateCustomerException(String message) {
        super(message);
    }
}
