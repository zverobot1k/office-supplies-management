package com.office.supplies.util;

import com.office.supplies.exception.ValidationException;

import java.math.BigDecimal;

/**
 * Разбор пользовательского ввода, не зависящий от конкретного UI.
 * Поддерживает русскую десятичную запятую, точку и пробелы между разрядами.
 */
public final class InputParsers {

    private InputParsers() {
    }

    public static BigDecimal parseOptionalDecimal(String text, String fieldName) {
        if (text == null || text.isBlank()) {
            return null;
        }
        return parseDecimal(text, fieldName);
    }

    public static BigDecimal parseDecimal(String text, String fieldName) {
        String normalized = normalizeNumber(text);
        if (normalized.isEmpty()) {
            throw new ValidationException("Поле «" + fieldName + "» обязательно для заполнения.");
        }
        try {
            return new BigDecimal(normalized);
        } catch (NumberFormatException e) {
            throw new ValidationException("Поле «" + fieldName + "» должно быть числом.");
        }
    }

    private static String normalizeNumber(String text) {
        if (text == null) {
            return "";
        }
        String value = text
                .replace('\u00A0', ' ')
                .replace(" ", "")
                .replace("₽", "")
                .replace("руб.", "")
                .replace("руб", "")
                .trim();
        // Если встречаются оба разделителя, последний считается десятичным.
        if (value.indexOf(',') >= 0 && value.indexOf('.') >= 0) {
            if (value.lastIndexOf(',') > value.lastIndexOf('.')) {
                value = value.replace(".", "");
            } else {
                value = value.replace(",", "");
            }
        }
        return value.replace(',', '.');
    }
}
