package com.office.supplies.exception;

/**
 * Базовое исключение приложения. Все ожидаемые ошибки наследуются от него,
 * чтобы консольный интерфейс мог показать понятное сообщение пользователю.
 */
public class AppException extends RuntimeException {

    public AppException(String message) {
        super(message);
    }

    public AppException(String message, Throwable cause) {
        super(message, cause);
    }
}
