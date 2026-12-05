package com.office.supplies.web.auth;

/* REST flow: Ошибка конфликта логина при создании аккаунта; GlobalExceptionHandler формирует HTTP 409. */

public class AccountConflictException extends RuntimeException {
    public AccountConflictException() {
        super("Username is already in use.");
    }
}
