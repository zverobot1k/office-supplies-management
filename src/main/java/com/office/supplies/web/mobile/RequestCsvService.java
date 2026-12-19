package com.office.supplies.web.mobile;

/* REST flow: CSV-импорт и экспорт заявок: предварительная проверка строк, группировка позиций и создание через RequestService. */

import com.office.supplies.exception.ValidationException;
import com.office.supplies.model.Employee;
import com.office.supplies.model.RequestInput;
import com.office.supplies.model.RequestStatus;
import com.office.supplies.model.SupplyItemInput;
import com.office.supplies.repository.EmployeeRepository;
import com.office.supplies.service.RequestService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class RequestCsvService {

    private static final String[] HEADER = {
            "requestId", "requestDate", "employeeEmail", "comment", "status", "archived",
            "tags", "itemName", "itemCategory", "itemQuantity", "itemUnit", "itemUnitPrice"
    };
    private static final int MAX_ITEMS_PER_REQUEST = 100;

    private final RequestExtrasRepository extras;
    private final EmployeeRepository employeeRepository;
    private final RequestService requestService;

    public RequestCsvService(RequestExtrasRepository extras,
                             EmployeeRepository employeeRepository,
                             RequestService requestService) {
        this.extras = extras;
        this.employeeRepository = employeeRepository;
        this.requestService = requestService;
    }

    public byte[] exportCsv(String query, RequestStatus status, Long employeeId,
                            LocalDate dateFrom, LocalDate dateTo, Boolean archived, String tag) {
        List<RequestExtrasRepository.CsvRow> rows = extras.findCsvRows(query, status, employeeId,
                dateFrom, dateTo, archived, tag);
        StringBuilder csv = new StringBuilder("\uFEFF");
        csv.append(String.join(",", HEADER)).append('\n');
        for (RequestExtrasRepository.CsvRow row : rows) {
            csv.append(escape(row.requestId()))
                    .append(',').append(escape(row.requestDate()))
                    .append(',').append(escape(row.employeeEmail()))
                    .append(',').append(escape(row.comment()))
                    .append(',').append(escape(row.status() == null ? "" : row.status().name()))
                    .append(',').append(row.archived())
                    .append(',').append(escape(row.tags()))
                    .append(',').append(escape(row.itemName()))
                    .append(',').append(escape(row.itemCategory()))
                    .append(',').append(row.itemQuantity() <= 0 ? "" : row.itemQuantity())
                    .append(',').append(escape(row.itemUnit()))
                    .append(',').append(row.itemUnitPrice() == null ? "" : row.itemUnitPrice().toPlainString())
                    .append('\n');
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    public MobileDtos.ImportValidation validateCsv(byte[] content) {
        return parseAndValidate(content).validation();
    }

    public MobileDtos.ImportResult importCsv(byte[] content) {
        Parsed parsed = parseAndValidate(content);
        if (parsed.validation().invalidRows() > 0) {
            throw new ValidationException("Импорт невозможен: исправьте ошибки в "
                    + parsed.validation().invalidRows() + " строках.");
        }
        int imported = 0;
        List<MobileDtos.ImportRowError> errors = new ArrayList<>();
        for (Group group : parsed.groups().values()) {
            try {
                RequestInput input = new RequestInput(
                        group.employee().id(),
                        group.requestDate(),
                        group.comment(),
                        group.items());
                var created = requestService.create(input);
                for (String tag : group.tags()) {
                    extras.addTag(created.id(), tag);
                }
                imported++;
            } catch (RuntimeException exception) {
                String message = exception.getMessage() == null
                        ? "Не удалось создать заявку."
                        : exception.getMessage();
                errors.add(new MobileDtos.ImportRowError(group.firstRow(), message));
            }
        }
        return new MobileDtos.ImportResult(imported, errors.size(), errors);
    }

    // ---------------------------------------------------------------- парсинг

    private Parsed parseAndValidate(byte[] content) {
        String text = new String(content, StandardCharsets.UTF_8);
        if (text.startsWith("\uFEFF")) {
            text = text.substring(1);
        }
        List<List<String>> rows = parseRows(text);
        if (rows.isEmpty()) {
            throw new ValidationException("CSV-файл пуст.");
        }

        Map<String, Integer> header = headerIndex(rows.get(0));
        int firstDataRow = header == null ? 0 : 1;
        if (header == null) {
            header = defaultHeaderIndex();
        }

        List<MobileDtos.ImportRowError> errors = new ArrayList<>();
        List<MobileDtos.ImportPreviewRow> preview = new ArrayList<>();
        Map<String, Group> groups = new LinkedHashMap<>();
        int totalRows = 0;
        int validRows = 0;

        for (int index = firstDataRow; index < rows.size(); index++) {
            List<String> row = rows.get(index);
            if (row.stream().allMatch(value -> value == null || value.isBlank())) {
                continue;
            }
            totalRows++;
            int physicalRow = index + 1;
            List<String> rowErrors = new ArrayList<>();

            String key = value(row, header, "requestId");
            if (key == null || key.isBlank()) {
                key = "row-" + physicalRow;
            }
            String dateText = value(row, header, "requestDate");
            String email = value(row, header, "employeeEmail");
            String comment = value(row, header, "comment");
            String tagsText = value(row, header, "tags");
            String itemName = value(row, header, "itemName");
            String itemCategory = value(row, header, "itemCategory");
            String quantityText = value(row, header, "itemQuantity");
            String itemUnit = value(row, header, "itemUnit");
            String priceText = value(row, header, "itemUnitPrice");

            LocalDate requestDate = null;
            if (isBlank(dateText)) {
                rowErrors.add("Не указана дата заявки.");
            } else {
                try {
                    requestDate = LocalDate.parse(dateText.trim());
                } catch (DateTimeParseException exception) {
                    rowErrors.add("Дата должна быть в формате YYYY-MM-DD.");
                }
            }

            Employee employee = null;
            if (isBlank(email)) {
                rowErrors.add("Не указан email сотрудника.");
            } else {
                employee = employeeRepository.findByEmail(email.trim()).orElse(null);
                if (employee == null) {
                    rowErrors.add("Сотрудник с email " + email.trim() + " не найден.");
                } else if (!employee.active()) {
                    rowErrors.add("Сотрудник " + email.trim() + " деактивирован.");
                }
            }

            if (comment != null && comment.length() > 1000) {
                rowErrors.add("Комментарий длиннее 1000 символов.");
            }
            if (isBlank(itemName)) {
                rowErrors.add("Не указано наименование позиции.");
            }
            if (isBlank(itemCategory)) {
                rowErrors.add("Не указана категория позиции.");
            }
            if (isBlank(itemUnit)) {
                rowErrors.add("Не указана единица измерения.");
            }

            int quantity = 0;
            if (isBlank(quantityText)) {
                rowErrors.add("Не указано количество.");
            } else {
                try {
                    quantity = Integer.parseInt(quantityText.trim());
                    if (quantity <= 0) {
                        rowErrors.add("Количество должно быть положительным.");
                    }
                } catch (NumberFormatException exception) {
                    rowErrors.add("Количество должно быть целым числом.");
                }
            }

            BigDecimal unitPrice = null;
            if (isBlank(priceText)) {
                rowErrors.add("Не указана цена за единицу.");
            } else {
                try {
                    unitPrice = new BigDecimal(priceText.trim().replace(',', '.'));
                    if (unitPrice.compareTo(BigDecimal.ZERO) < 0) {
                        rowErrors.add("Цена не может быть отрицательной.");
                    }
                } catch (NumberFormatException exception) {
                    rowErrors.add("Цена должна быть числом.");
                }
            }

            List<String> tags = new ArrayList<>();
            if (!isBlank(tagsText)) {
                for (String tag : tagsText.split("[;|]")) {
                    String normalized = tag.trim();
                    if (normalized.isEmpty()) {
                        continue;
                    }
                    if (normalized.length() > 50 || !normalized.matches("[\\p{L}\\p{N} _-]+")) {
                        rowErrors.add("Некорректный тег «" + normalized + "».");
                    } else {
                        tags.add(normalized);
                    }
                }
            }

            if (rowErrors.isEmpty()) {
                Group group = groups.get(key);
                if (group == null) {
                    group = new Group(physicalRow, requestDate, employee, comment);
                    groups.put(key, group);
                }
                if (!group.requestDate().equals(requestDate)
                        || group.employee().id() != employee.id()
                        || !java.util.Objects.equals(group.comment(), comment)) {
                    rowErrors.add("Строки с одинаковым requestId должны иметь одну дату, сотрудника и комментарий.");
                } else if (group.items().size() >= MAX_ITEMS_PER_REQUEST) {
                    rowErrors.add("В заявке не может быть более " + MAX_ITEMS_PER_REQUEST + " позиций.");
                } else if (!group.itemNames().add(itemName.trim().toLowerCase(Locale.ROOT))) {
                    rowErrors.add("Позиция «" + itemName.trim() + "» повторяется в одной заявке.");
                } else {
                    group.items().add(new SupplyItemInput(itemName.trim(), itemCategory.trim(),
                            quantity, itemUnit.trim(), unitPrice));
                    group.tags().addAll(tags);
                }
            }

            if (rowErrors.isEmpty()) {
                validRows++;
                if (preview.size() < 20) {
                    preview.add(new MobileDtos.ImportPreviewRow(physicalRow, key, requestDate,
                            email.trim(), itemName.trim(), quantity, unitPrice));
                }
            } else {
                errors.add(new MobileDtos.ImportRowError(physicalRow, String.join(" ", rowErrors)));
            }
        }

        MobileDtos.ImportValidation validation = new MobileDtos.ImportValidation(
                totalRows, validRows, totalRows - validRows, errors, preview);
        return new Parsed(validation, groups);
    }

    private static List<List<String>> parseRows(String text) {
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        for (int index = 0; index < text.length(); index++) {
            char character = text.charAt(index);
            if (quoted) {
                if (character == '"') {
                    if (index + 1 < text.length() && text.charAt(index + 1) == '"') {
                        field.append('"');
                        index++;
                    } else {
                        quoted = false;
                    }
                } else {
                    field.append(character);
                }
            } else if (character == '"') {
                quoted = true;
            } else if (character == ',') {
                row.add(field.toString());
                field.setLength(0);
            } else if (character == '\n') {
                row.add(field.toString());
                field.setLength(0);
                rows.add(row);
                row = new ArrayList<>();
            } else if (character != '\r') {
                field.append(character);
            }
        }
        if (field.length() > 0 || !row.isEmpty()) {
            row.add(field.toString());
            rows.add(row);
        }
        return rows;
    }

    private static Map<String, Integer> headerIndex(List<String> firstRow) {
        Map<String, Integer> index = new LinkedHashMap<>();
        for (int position = 0; position < firstRow.size(); position++) {
            String name = firstRow.get(position);
            if (name == null) {
                continue;
            }
            String normalized = name.trim();
            if (normalized.startsWith("\uFEFF")) {
                normalized = normalized.substring(1);
            }
            for (String expected : HEADER) {
                if (expected.equalsIgnoreCase(normalized)) {
                    index.put(expected, position);
                }
            }
        }
        return index.containsKey("requestDate") && index.containsKey("employeeEmail")
                ? index : null;
    }

    private static Map<String, Integer> defaultHeaderIndex() {
        Map<String, Integer> index = new LinkedHashMap<>();
        for (int position = 0; position < HEADER.length; position++) {
            index.put(HEADER[position], position);
        }
        return index;
    }

    private static String value(List<String> row, Map<String, Integer> header, String column) {
        Integer position = header.get(column);
        if (position == null || position >= row.size()) {
            return null;
        }
        return row.get(position);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String escape(Object value) {
        if (value == null) {
            return "";
        }
        String text = value.toString();
        if (text.contains(",") || text.contains("\"") || text.contains("\n") || text.contains("\r")) {
            return '"' + text.replace("\"", "\"\"") + '"';
        }
        return text;
    }

    private record Parsed(MobileDtos.ImportValidation validation, Map<String, Group> groups) {
    }

    private static final class Group {

        private final int firstRow;
        private final LocalDate requestDate;
        private final Employee employee;
        private final String comment;
        private final List<SupplyItemInput> items = new ArrayList<>();
        private final List<String> tags = new ArrayList<>();
        private final Set<String> itemNames = new LinkedHashSet<>();

        private Group(int firstRow, LocalDate requestDate, Employee employee, String comment) {
            this.firstRow = firstRow;
            this.requestDate = requestDate;
            this.employee = employee;
            this.comment = comment;
        }

        private int firstRow() {
            return firstRow;
        }

        private LocalDate requestDate() {
            return requestDate;
        }

        private Employee employee() {
            return employee;
        }

        private String comment() {
            return comment;
        }

        private List<SupplyItemInput> items() {
            return items;
        }

        private List<String> tags() {
            return tags;
        }

        private Set<String> itemNames() {
            return itemNames;
        }
    }
}
