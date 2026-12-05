package com.office.supplies.exception;

/* REST flow: Ошибка доступа к БД из репозитория; REST GlobalExceptionHandler логирует её и формирует безопасный HTTP 500. */

public class DataAccessException extends AppException {

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
