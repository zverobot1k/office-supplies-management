package com.office.supplies.web.auth;

/* REST flow: Ошибка неверных учётных данных/refresh-токена; GlobalExceptionHandler формирует ответ 401. */

public class AuthFailureException extends RuntimeException {
    public AuthFailureException() {
        super("Invalid username or password.");
    }
}
