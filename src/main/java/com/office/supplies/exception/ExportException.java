package com.office.supplies.exception;

/* REST flow: Ошибка подготовки экспортного файла; REST GlobalExceptionHandler преобразует её в HTTP-ошибку экспорта. */

public class ExportException extends AppException {

    public ExportException(String message) {
        super(message);
    }

    public ExportException(String message, Throwable cause) {
        super(message, cause);
    }
}
