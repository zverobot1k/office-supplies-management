package com.office.supplies.ui.javafx.support;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Единые форматы отображения дат и денежных сумм в JavaFX-интерфейсе.
 */
public final class Formats {

    private static final Locale RU = Locale.forLanguageTag("ru-RU");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy", RU);
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", RU);
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("LLL yy", RU);

    private Formats() {
    }

    public static String date(LocalDate value) {
        return value == null ? "—" : DATE.format(value);
    }

    public static String dateTime(LocalDateTime value) {
        return value == null ? "—" : DATE_TIME.format(value);
    }

    public static String month(YearMonth value) {
        return value == null ? "—" : MONTH.format(value);
    }

    public static String money(BigDecimal value) {
        BigDecimal amount = value == null ? BigDecimal.ZERO : value;
        DecimalFormat format = new DecimalFormat("#,##0.00",
                DecimalFormatSymbols.getInstance(RU));
        return format.format(amount) + "\u00A0₽";
    }

    public static String number(long value) {
        return new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(RU)).format(value);
    }

    public static String textOrDash(String value) {
        return value == null || value.isBlank() ? "—" : value;
    }
}
