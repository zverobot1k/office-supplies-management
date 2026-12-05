package com.office.supplies.exception;

/* REST flow: Исключение проверки во внутреннем сервисном слое; в REST его преобразует GlobalExceptionHandler. */

public class ValidationException extends AppException {

    public ValidationException(String message) {
        super(message);
    }
}
