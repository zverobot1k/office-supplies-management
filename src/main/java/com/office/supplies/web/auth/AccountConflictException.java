package com.office.supplies.web.auth;

public class AccountConflictException extends RuntimeException {
    public AccountConflictException() {
        super("Username is already in use.");
    }
}
