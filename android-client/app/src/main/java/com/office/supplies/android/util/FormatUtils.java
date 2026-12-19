package com.office.supplies.android.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;

/**
 * Форматирование дат, времени и денежных сумм для интерфейса.
 */
public final class FormatUtils {

    private static final Locale RU = new Locale("ru", "RU");
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    private FormatUtils() {
    }

    public static String money(BigDecimal value) {
        BigDecimal safe = value == null ? BigDecimal.ZERO : value;
        NumberFormat format = NumberFormat.getNumberInstance(RU);
        format.setMinimumFractionDigits(2);
        format.setMaximumFractionDigits(2);
        return format.format(safe.setScale(2, RoundingMode.HALF_UP)) + " ₽";
    }

    public static String number(BigDecimal value) {
        BigDecimal safe = value == null ? BigDecimal.ZERO : value;
        NumberFormat format = NumberFormat.getNumberInstance(RU);
        format.setMinimumFractionDigits(2);
        format.setMaximumFractionDigits(2);
        return format.format(safe.setScale(2, RoundingMode.HALF_UP));
    }

    public static String date(String isoDate) {
        if (isoDate == null || isoDate.isBlank()) {
            return "—";
        }
        try {
            return LocalDate.parse(isoDate).format(DATE_FORMAT);
        } catch (DateTimeParseException exception) {
            return isoDate;
        }
    }

    public static String dateTime(String isoDateTime) {
        if (isoDateTime == null || isoDateTime.isBlank()) {
            return "—";
        }
        try {
            return LocalDateTime.parse(isoDateTime).format(DATE_TIME_FORMAT);
        } catch (DateTimeParseException exception) {
            if (isoDateTime.length() >= 16) {
                try {
                    return LocalDateTime.parse(isoDateTime.substring(0, 16)).format(DATE_TIME_FORMAT);
                } catch (DateTimeParseException ignored) {
                    return isoDateTime;
                }
            }
            return isoDateTime;
        }
    }

    public static String text(String value) {
        return value == null || value.isBlank() ? "—" : value;
    }

    public static String todayIso() {
        return LocalDate.now().toString();
    }
}
