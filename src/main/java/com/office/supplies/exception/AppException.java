package com.office.supplies.exception;

/* REST flow: Базовое исключение приложения для ошибок, которые могут подняться через сервисный слой к REST-обработчику. */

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
