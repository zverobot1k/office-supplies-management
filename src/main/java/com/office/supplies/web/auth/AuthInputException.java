package com.office.supplies.web.auth;

/* REST flow: Ошибка входных auth-данных из AuthService; GlobalExceptionHandler формирует HTTP 400. */

public class AuthInputException extends RuntimeException {
    public AuthInputException(String message) {
        super(message);
    }
}
