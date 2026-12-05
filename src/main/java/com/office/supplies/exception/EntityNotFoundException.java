package com.office.supplies.exception;

/* REST flow: Сигнал, что запрошенная запись не найдена в сценарии/репозитории; GlobalExceptionHandler отдаёт REST 404. */

public class EntityNotFoundException extends AppException {

    public EntityNotFoundException(String message) {
        super(message);
    }
}
