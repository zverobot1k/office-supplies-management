package com.office.supplies.exception;

/* REST flow: Исключение нарушения бизнес-правил сервиса; в REST его преобразует GlobalExceptionHandler в клиентский HTTP-ответ. */

public class BusinessException extends AppException {

    public BusinessException(String message) {
        super(message);
    }
}
