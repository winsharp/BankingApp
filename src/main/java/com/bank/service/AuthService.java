package com.bank.service;

import com.bank.dao.CustomerDao;
import com.bank.dao.DaoException;
import com.bank.model.Customer;
import com.bank.service.exceptions.AuthenticationException;
import com.bank.service.exceptions.DuplicateCustomerException;
import com.bank.service.exceptions.ValidationException;

import java.util.regex.Pattern;

/**
 * Handles customer registration, login, and profile updates (US-01..US-04).
 * Depends only on the {@link CustomerDao} interface, so it behaves
 * identically regardless of which database is configured.
 */
public class AuthService {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[\\w.+-]+@[\\w-]+\\.[a-zA-Z]{2,}$");

    private final CustomerDao customerDao;

    public AuthService(CustomerDao customerDao) {
        this.customerDao = customerDao;
    }

    public Customer register(String username, String password, String fullName, String email)
            throws ValidationException, DuplicateCustomerException, DaoException {

        validateUsername(username);
        validatePassword(password);
        validateFullName(fullName);
        validateEmail(email);

        if (customerDao.existsByUsername(username)) {
            throw new DuplicateCustomerException("Username '" + username + "' is already taken");
        }

        Customer customer = new Customer(username, PasswordHasher.hash(password), fullName, email);
        return customerDao.create(customer);
    }

    public Customer login(String username, String password)
            throws AuthenticationException, DaoException {

        Customer customer = customerDao.findByUsername(username)
                .orElseThrow(() -> new AuthenticationException("Invalid username or password"));

        if (!PasswordHasher.matches(password, customer.getPasswordHash())) {
            throw new AuthenticationException("Invalid username or password");
        }
        return customer;
    }

    public void updateProfile(Customer customer, String fullName, String email)
            throws ValidationException, DaoException {

        validateFullName(fullName);
        validateEmail(email);

        customer.setFullName(fullName);
        customer.setEmail(email);
        customerDao.update(customer);
    }

    private void validateUsername(String username) throws ValidationException {
        if (username == null || username.trim().length() < 3) {
            throw new ValidationException("Username must be at least 3 characters");
        }
    }

    private void validatePassword(String password) throws ValidationException {
        if (password == null || password.length() < 6) {
            throw new ValidationException("Password must be at least 6 characters");
        }
    }

    private void validateFullName(String fullName) throws ValidationException {
        if (fullName == null || fullName.trim().isEmpty()) {
            throw new ValidationException("Full name is required");
        }
    }

    private void validateEmail(String email) throws ValidationException {
        if (email == null || !EMAIL_PATTERN.matcher(email).matches()) {
            throw new ValidationException("A valid email address is required");
        }
    }
}
