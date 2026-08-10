package com.bank.service;

import com.bank.dao.fake.FakeCustomerDao;
import com.bank.model.Customer;
import com.bank.service.exceptions.AuthenticationException;
import com.bank.service.exceptions.DuplicateCustomerException;
import com.bank.service.exceptions.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AuthServiceTest {

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(new FakeCustomerDao());
    }

    @Test
    void registerSucceedsWithValidData() throws Exception {
        Customer customer = authService.register("jsmith", "secret123", "Jane Smith", "jane@example.com");

        assertNotNull(customer.getId());
        assertEquals("jsmith", customer.getUsername());
        assertNotEquals("secret123", customer.getPasswordHash(), "password must never be stored in plain text");
    }

    @Test
    void registerRejectsDuplicateUsername() throws Exception {
        authService.register("jsmith", "secret123", "Jane Smith", "jane@example.com");

        assertThrows(DuplicateCustomerException.class, () ->
                authService.register("jsmith", "anotherPass1", "Someone Else", "other@example.com"));
    }

    @Test
    void registerRejectsShortPassword() {
        assertThrows(ValidationException.class, () ->
                authService.register("newuser", "abc", "New User", "new@example.com"));
    }

    @Test
    void registerRejectsInvalidEmail() {
        assertThrows(ValidationException.class, () ->
                authService.register("newuser", "secret123", "New User", "not-an-email"));
    }

    @Test
    void loginSucceedsWithCorrectCredentials() throws Exception {
        authService.register("jsmith", "secret123", "Jane Smith", "jane@example.com");

        Customer loggedIn = authService.login("jsmith", "secret123");

        assertEquals("jsmith", loggedIn.getUsername());
    }

    @Test
    void loginFailsWithWrongPassword() throws Exception {
        authService.register("jsmith", "secret123", "Jane Smith", "jane@example.com");

        assertThrows(AuthenticationException.class, () -> authService.login("jsmith", "wrongPassword"));
    }

    @Test
    void loginFailsForUnknownUsername() {
        assertThrows(AuthenticationException.class, () -> authService.login("ghost", "whatever1"));
    }
}
