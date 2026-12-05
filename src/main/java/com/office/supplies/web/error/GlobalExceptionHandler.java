package com.office.supplies.web.error;

/* REST flow: Общий выход ошибок REST: переводит исключения разных слоёв в HTTP Problem Details. */

import com.office.supplies.exception.BusinessException;
import com.office.supplies.exception.DataAccessException;
import com.office.supplies.exception.EntityNotFoundException;
import com.office.supplies.exception.ExportException;
import com.office.supplies.exception.ValidationException;
import com.office.supplies.web.auth.AccountConflictException;
import com.office.supplies.web.auth.AuthFailureException;
import com.office.supplies.web.auth.AuthInputException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.net.URI;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Единая обработка ошибок REST API.
 *
 * <p>Ответы строятся на стандарте RFC 7807 (Problem Details for HTTP APIs):
 * клиент получает машиночитаемые {@code type/title/status/detail/instance}
 * вместо HTML-страницы ошибки или stack trace.</p>
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(AuthFailureException.class)
    public ProblemDetail handleAuthenticationFailure(AuthFailureException exception,
                                                     HttpServletRequest request) {
        return problem(HttpStatus.UNAUTHORIZED, "Authentication failed",
                "Invalid username, password, or refresh token.", request);
    }

    @ExceptionHandler(AccountConflictException.class)
    public ProblemDetail handleAccountConflict(AccountConflictException exception,
                                               HttpServletRequest request) {
        return problem(HttpStatus.CONFLICT, "Account already exists",
                "The username is already in use.", request);
    }

    @ExceptionHandler(AuthInputException.class)
    public ProblemDetail handleAuthInput(AuthInputException exception, HttpServletRequest request) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid authentication request",
                exception.getMessage(), request);
    }

    @ExceptionHandler(EntityNotFoundException.class)
    public ProblemDetail handleNotFound(EntityNotFoundException exception,
                                        HttpServletRequest request) {
        return problem(HttpStatus.NOT_FOUND, "Объект не найден",
                exception.getMessage(), request);
    }

    @ExceptionHandler(ValidationException.class)
    public ProblemDetail handleValidation(ValidationException exception,
                                          HttpServletRequest request) {
        return problem(HttpStatus.BAD_REQUEST, "Ошибка валидации",
                exception.getMessage(), request);
    }

    @ExceptionHandler(BusinessException.class)
    public ProblemDetail handleBusiness(BusinessException exception,
                                        HttpServletRequest request) {
        return problem(HttpStatus.UNPROCESSABLE_ENTITY, "Нарушение бизнес-правила",
                exception.getMessage(), request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleBeanValidation(MethodArgumentNotValidException exception,
                                              HttpServletRequest request) {
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, "Ошибка валидации",
                "Запрос содержит некорректные поля.", request);
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError fieldError : exception.getBindingResult().getFieldErrors()) {
            errors.putIfAbsent(fieldError.getField(), fieldError.getDefaultMessage());
        }
        problem.setProperty("errors", errors);
        return problem;
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ProblemDetail handleConstraintViolation(ConstraintViolationException exception,
                                                   HttpServletRequest request) {
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, "Ошибка валидации",
                "Некорректные параметры запроса.", request);
        Map<String, String> errors = new LinkedHashMap<>();
        for (ConstraintViolation<?> violation : exception.getConstraintViolations()) {
            errors.put(violation.getPropertyPath().toString(), violation.getMessage());
        }
        problem.setProperty("errors", errors);
        return problem;
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ProblemDetail handleTypeMismatch(MethodArgumentTypeMismatchException exception,
                                            HttpServletRequest request) {
        String detail = "Параметр «" + exception.getName()
                + "» имеет недопустимое значение: " + exception.getValue() + ".";
        return problem(HttpStatus.BAD_REQUEST, "Некорректный параметр", detail, request);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail handleUnreadable(HttpMessageNotReadableException exception,
                                          HttpServletRequest request) {
        return problem(HttpStatus.BAD_REQUEST, "Некорректный JSON",
                "Проверьте синтаксис JSON и допустимость значений полей.", request);
    }

    @ExceptionHandler(DataAccessException.class)
    public ProblemDetail handleDataAccess(DataAccessException exception,
                                          HttpServletRequest request) {
        LOGGER.error("Ошибка доступа к данным", exception);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "Ошибка базы данных",
                "Не удалось выполнить операцию с базой данных.", request);
    }

    @ExceptionHandler(ExportException.class)
    public ProblemDetail handleExport(ExportException exception,
                                      HttpServletRequest request) {
        LOGGER.error("Ошибка экспорта", exception);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "Ошибка экспорта",
                "Не удалось сформировать Excel-файл.", request);
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpected(Exception exception, HttpServletRequest request) {
        LOGGER.error("Непредвиденная ошибка API", exception);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "Внутренняя ошибка сервера",
                "Непредвиденная ошибка. Попробуйте повторить запрос позже.", request);
    }

    private static ProblemDetail problem(HttpStatus status, String title, String detail,
                                         HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status,
                detail == null || detail.isBlank() ? title : detail);
        problem.setTitle(title);
        problem.setInstance(URI.create(request.getRequestURI()));
        problem.setProperty("timestamp", OffsetDateTime.now());
        return problem;
    }
}
