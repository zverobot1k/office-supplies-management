package com.office.supplies.exception;

/* REST flow: Ошибка конфигурации приложения при запуске; возникает до обработки REST-запросов. */

public class ConfigurationException extends AppException {

    public ConfigurationException(String message) {
        super(message);
    }

    public ConfigurationException(String message, Throwable cause) {
        super(message, cause);
    }
}
