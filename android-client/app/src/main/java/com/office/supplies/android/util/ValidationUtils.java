package com.office.supplies.android.util;

import android.util.Patterns;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Клиентская валидация форм. Сервер повторяет все проверки, но пользователь
 * получает понятные сообщения сразу.
 */
public final class ValidationUtils {

    private ValidationUtils() {
    }

    public static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    public static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    public static String validateRequired(String value, String fieldName, int min, int max) {
        if (isBlank(value)) {
            return "Поле «" + fieldName + "» обязательно.";
        }
        String normalized = value.trim();
        if (normalized.length() < min || normalized.length() > max) {
            return "Поле «" + fieldName + "» должно содержать от " + min + " до " + max + " символов.";
        }
        return null;
    }

    public static String validateEmail(String value) {
        if (isBlank(value)) {
            return "Email обязателен.";
        }
        String normalized = value.trim();
        if (normalized.length() > 200 || !Patterns.EMAIL_ADDRESS.matcher(normalized).matches()) {
            return "Введите корректный email.";
        }
        return null;
    }

    public static Integer parsePositiveInt(String value, String fieldName) {
        if (isBlank(value)) {
            return null;
        }
        try {
            int parsed = Integer.parseInt(value.trim());
            return parsed > 0 ? parsed : null;
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    public static BigDecimal parseMoney(String value) {
        if (isBlank(value)) {
            return null;
        }
        try {
            BigDecimal parsed = new BigDecimal(value.trim().replace(',', '.').replace(" ", ""));
            return parsed.compareTo(BigDecimal.ZERO) < 0 ? null : parsed;
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    public static LocalDate parseIsoDate(String value) {
        if (isBlank(value)) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException exception) {
            return null;
        }
    }

    /**
     * Возвращает null, если пароль удовлетворяет политике backend, иначе текст ошибки.
     */
    public static String validatePassword(String password) {
        if (password == null || password.length() < 12) {
            return "Пароль должен содержать не менее 12 символов.";
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            return "Пароль не должен превышать 72 байта.";
        }
        boolean lower = false;
        boolean upper = false;
        boolean digit = false;
        boolean symbol = false;
        for (char character : password.toCharArray()) {
            lower |= Character.isLowerCase(character);
            upper |= Character.isUpperCase(character);
            digit |= Character.isDigit(character);
            symbol |= !Character.isLetterOrDigit(character);
        }
        if (!(lower && upper && digit && symbol)) {
            return "Пароль должен содержать строчную и прописную буквы, цифру и спецсимвол.";
        }
        return null;
    }

    /**
     * Разбирает строку тегов через запятую/точку с запятой и проверяет каждый тег.
     */
    public static List<String> parseTags(String value, List<String> errors) {
        Set<String> tags = new LinkedHashSet<>();
        if (isBlank(value)) {
            return new ArrayList<>();
        }
        for (String raw : value.split("[,;]")) {
            String tag = raw.trim();
            if (tag.isEmpty()) {
                continue;
            }
            if (!isValidTag(tag)) {
                errors.add("Некорректный тег «" + tag + "»: допустимы буквы, цифры, пробел, дефис и подчёркивание (до 50 символов).");
            } else {
                tags.add(tag);
            }
        }
        return new ArrayList<>(tags);
    }

    public static boolean isValidTag(String tag) {
        return tag != null && tag.length() <= 50
                && tag.matches("[\\p{L}\\p{N} _-]+");
    }

    public static String displayStatus(String status) {
        if (status == null) {
            return "";
        }
        return switch (status) {
            case "NEW" -> "Новая";
            case "APPROVED" -> "Согласована";
            case "REJECTED" -> "Отклонена";
            case "COMPLETED" -> "Выполнена";
            case "CANCELLED" -> "Отменена";
            default -> status;
        };
    }

    public static String roleName(String role) {
        if (role == null) {
            return "";
        }
        return switch (role.toUpperCase(Locale.ROOT)) {
            case "ADMIN" -> "Администратор";
            case "EDITOR" -> "Редактор";
            case "VIEWER" -> "Наблюдатель";
            default -> role;
        };
    }
}
