package com.office.supplies.util;

/* REST flow: Общие проверки и нормализация бизнес-данных: сервисы вызывают их после Bean Validation, чтобы те же правила действовали не только для REST. */

import com.office.supplies.exception.ValidationException;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Единые правила нормализации и проверки пользовательского ввода.
 * Валидация не зависит от UI и используется сервисным слоем.
 */
public final class Validators {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern WHITESPACE_PATTERN = Pattern.compile("\\s+");

    private Validators() {
    }

    public static String requireText(String value, String fieldName, int minLength, int maxLength) {
        String normalized = normalizeSpaces(value);
        if (normalized.isEmpty()) {
            throw new ValidationException("Поле «" + fieldName + "» обязательно для заполнения.");
        }
        if (normalized.length() < minLength) {
            throw new ValidationException("Поле «" + fieldName + "» должно содержать не менее "
                    + minLength + " символов.");
        }
        if (normalized.length() > maxLength) {
            throw new ValidationException("Поле «" + fieldName + "» не должно превышать "
                    + maxLength + " символов.");
        }
        return normalized;
    }

    public static String optionalText(String value, String fieldName, int maxLength) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = normalizeSpaces(value);
        if (normalized.length() > maxLength) {
            throw new ValidationException("Поле «" + fieldName + "» не должно превышать "
                    + maxLength + " символов.");
        }
        return normalized;
    }

    public static String requireEmail(String value) {
        String email = Objects.requireNonNullElse(value, "").trim().toLowerCase(Locale.ROOT);
        if (email.isEmpty()) {
            throw new ValidationException("Email обязателен для заполнения.");
        }
        if (email.length() > 200) {
            throw new ValidationException("Email не должен превышать 200 символов.");
        }
        if (!EMAIL_PATTERN.matcher(email).matches()) {
            throw new ValidationException("Некорректный email: " + email);
        }
        return email;
    }

    public static int requireIntInRange(int value, String fieldName, int min, int max) {
        if (value < min || value > max) {
            throw new ValidationException("Поле «" + fieldName + "» должно быть в диапазоне от "
                    + min + " до " + max + ".");
        }
        return value;
    }

    public static BigDecimal requireMoney(BigDecimal value, String fieldName,
                                          BigDecimal min, BigDecimal max) {
        if (value == null) {
            throw new ValidationException("Поле «" + fieldName + "» обязательно для заполнения.");
        }
        if (value.scale() > 2) {
            throw new ValidationException("Поле «" + fieldName + "» не может содержать больше двух знаков после запятой.");
        }
        if (value.compareTo(min) < 0 || value.compareTo(max) > 0) {
            throw new ValidationException("Поле «" + fieldName + "» должно быть в диапазоне от "
                    + min.toPlainString() + " до " + max.toPlainString() + ".");
        }
        return value.setScale(2);
    }

    public static String normalizeSpaces(String value) {
        if (value == null) {
            return "";
        }
        return WHITESPACE_PATTERN.matcher(value.trim()).replaceAll(" ");
    }

    public static String key(String value) {
        return normalizeSpaces(value).toLowerCase(Locale.ROOT);
    }

    public static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
