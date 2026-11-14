package com.office.supplies.ui;

import java.io.PrintStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Scanner;

/**
 * Ввод/вывод консольного интерфейса. Здесь сосредоточены только технические
 * операции чтения и форматирования, без бизнес-логики.
 */
public final class ConsoleIO {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter DATE_TIME_FORMAT =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("MM.yyyy");
    private static final Locale RU_LOCALE = Locale.forLanguageTag("ru-RU");

    private final Scanner scanner;
    private final PrintStream out;
    private final NumberFormat moneyFormat;

    public ConsoleIO() {
        this.scanner = new Scanner(System.in, StandardCharsets.UTF_8);
        this.out = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        this.moneyFormat = NumberFormat.getNumberInstance(RU_LOCALE);
        this.moneyFormat.setMinimumFractionDigits(2);
        this.moneyFormat.setMaximumFractionDigits(2);
    }

    public void println(String text) {
        out.println(text);
    }

    public void println() {
        out.println();
    }

    public void blank() {
        out.println();
    }

    public void error(String message) {
        out.println("[ОШИБКА] " + message);
    }

    public void success(String message) {
        out.println("[OK] " + message);
    }

    public void warn(String message) {
        out.println("[ВНИМАНИЕ] " + message);
    }

    public String readLine(String prompt) {
        out.print(prompt + ": ");
        out.flush();
        if (!scanner.hasNextLine()) {
            throw new InputClosedException();
        }
        return scanner.nextLine().trim();
    }

    public String readLineWithDefault(String prompt, String defaultValue) {
        boolean hasDefault = defaultValue != null && !defaultValue.isBlank();
        out.print(prompt + (hasDefault ? " [" + defaultValue + "]" : "") + ": ");
        out.flush();
        if (!scanner.hasNextLine()) {
            throw new InputClosedException();
        }
        String value = scanner.nextLine().trim();
        if (value.isEmpty()) {
            return defaultValue == null ? "" : defaultValue;
        }
        return value;
    }

    public String readOptionalLine(String prompt) {
        out.print(prompt + " (Enter — пропустить): ");
        out.flush();
        if (!scanner.hasNextLine()) {
            throw new InputClosedException();
        }
        String value = scanner.nextLine().trim();
        return value.isEmpty() ? null : value;
    }

    public int readInt(String prompt) {
        while (true) {
            String value = readLine(prompt);
            try {
                return Integer.parseInt(value);
            } catch (NumberFormatException e) {
                error("Введите целое число.");
            }
        }
    }

    public int readIntInRange(String prompt, int min, int max) {
        while (true) {
            int value = readInt(prompt + " (" + min + "–" + max + ")");
            if (value >= min && value <= max) {
                return value;
            }
            error("Число должно быть в диапазоне от " + min + " до " + max + ".");
        }
    }

    public int readIntWithDefault(String prompt, int defaultValue, int min, int max) {
        while (true) {
            String value = readLineWithDefault(prompt + " (" + min + "–" + max + ")", String.valueOf(defaultValue));
            try {
                int parsed = Integer.parseInt(value);
                if (parsed >= min && parsed <= max) {
                    return parsed;
                }
                error("Число должно быть в диапазоне от " + min + " до " + max + ".");
            } catch (NumberFormatException e) {
                error("Введите целое число.");
            }
        }
    }

    public long readPositiveLong(String prompt) {
        while (true) {
            String value = readLine(prompt);
            try {
                long parsed = Long.parseLong(value);
                if (parsed > 0) {
                    return parsed;
                }
                error("Введите положительное целое число.");
            } catch (NumberFormatException e) {
                error("Введите целое число.");
            }
        }
    }

    public Long readOptionalPositiveLong(String prompt) {
        while (true) {
            String value = readOptionalLine(prompt);
            if (value == null) {
                return null;
            }
            try {
                long parsed = Long.parseLong(value);
                if (parsed > 0) {
                    return parsed;
                }
                error("Введите положительное целое число или оставьте поле пустым.");
            } catch (NumberFormatException e) {
                error("Введите целое число или оставьте поле пустым.");
            }
        }
    }

    public BigDecimal readDecimal(String prompt) {
        while (true) {
            String value = readLine(prompt);
            try {
                return parseDecimal(value);
            } catch (NumberFormatException e) {
                error("Введите число, например 349.90 или 349,90.");
            }
        }
    }

    public BigDecimal readOptionalDecimal(String prompt) {
        while (true) {
            String value = readOptionalLine(prompt);
            if (value == null) {
                return null;
            }
            try {
                return parseDecimal(value);
            } catch (NumberFormatException e) {
                error("Введите число или оставьте поле пустым.");
            }
        }
    }

    public LocalDate readDate(String prompt, LocalDate defaultValue) {
        while (true) {
            String suffix = defaultValue == null ? "" : " [" + DATE_FORMAT.format(defaultValue) + "]";
            String value = readLine(prompt + suffix);
            if (value.isEmpty() && defaultValue != null) {
                return defaultValue;
            }
            try {
                return parseDate(value);
            } catch (DateTimeParseException e) {
                error("Введите дату в формате дд.мм.гггг.");
            }
        }
    }

    public LocalDate readOptionalDate(String prompt) {
        while (true) {
            String value = readOptionalLine(prompt);
            if (value == null) {
                return null;
            }
            try {
                return parseDate(value);
            } catch (DateTimeParseException e) {
                error("Введите дату в формате дд.мм.гггг или оставьте поле пустым.");
            }
        }
    }

    public boolean confirm(String prompt) {
        while (true) {
            String value = readLine(prompt + " (д/н)").toLowerCase(Locale.ROOT);
            if (value.equals("д") || value.equals("да") || value.equals("y") || value.equals("yes")) {
                return true;
            }
            if (value.equals("н") || value.equals("нет") || value.equals("n") || value.equals("no")) {
                return false;
            }
            error("Ответьте «д» или «н».");
        }
    }

    public String formatMoney(BigDecimal value) {
        return moneyFormat.format(value == null ? BigDecimal.ZERO : value) + " ₽";
    }

    public String formatDate(LocalDate value) {
        return value == null ? "" : DATE_FORMAT.format(value);
    }

    public String formatDateTime(LocalDateTime value) {
        return value == null ? "" : DATE_TIME_FORMAT.format(value);
    }

    public String formatMonth(YearMonth value) {
        return MONTH_FORMAT.format(value);
    }

    public static String truncate(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        if (value.length() <= maxLength) {
            return value;
        }
        if (maxLength <= 1) {
            return value.substring(0, maxLength);
        }
        return value.substring(0, maxLength - 1) + "…";
    }

    private static BigDecimal parseDecimal(String value) {
        String normalized = value.replace(" ", "").replace(',', '.');
        return new BigDecimal(normalized).setScale(2, RoundingMode.HALF_UP);
    }

    private static LocalDate parseDate(String value) {
        try {
            return LocalDate.parse(value, DateTimeFormatter.ofPattern("d.M.yyyy"));
        } catch (DateTimeParseException ignored) {
            return LocalDate.parse(value, DateTimeFormatter.ISO_LOCAL_DATE);
        }
    }
}
