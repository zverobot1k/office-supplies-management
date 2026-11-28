package com.office.supplies.web.auth;

public class AuthFailureException extends RuntimeException {
    public AuthFailureException() {
        super("Invalid username or password.");
    }
}
