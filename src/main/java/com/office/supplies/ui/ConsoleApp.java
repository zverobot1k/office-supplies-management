package com.office.supplies.ui;

import com.office.supplies.controller.EmployeeController;
import com.office.supplies.controller.ExportController;
import com.office.supplies.controller.RequestController;
import com.office.supplies.controller.StatisticsController;
import com.office.supplies.exception.AppException;
import com.office.supplies.exception.BusinessException;
import com.office.supplies.exception.EntityNotFoundException;
import com.office.supplies.exception.ValidationException;
import com.office.supplies.model.Employee;
import com.office.supplies.model.EmployeeFilter;
import com.office.supplies.model.EmployeeInput;
import com.office.supplies.model.EmployeeSortField;
import com.office.supplies.model.RequestFilter;
import com.office.supplies.model.RequestInput;
import com.office.supplies.model.RequestSortField;
import com.office.supplies.model.RequestStatus;
import com.office.supplies.model.RequestSummary;
import com.office.supplies.model.SortDirection;
import com.office.supplies.model.SupplyItem;
import com.office.supplies.model.SupplyItemInput;
import com.office.supplies.model.SupplyRequest;
import com.office.supplies.model.stats.CategoryStat;
import com.office.supplies.model.stats.EmployeeStat;
import com.office.supplies.model.stats.MonthlyStat;
import com.office.supplies.model.stats.OverallStats;
import com.office.supplies.model.stats.StatusStat;
import com.office.supplies.service.SeedDataService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class ConsoleApp {

    private static final Logger LOGGER = LoggerFactory.getLogger(ConsoleApp.class);

    private final ConsoleIO io;
    private final EmployeeController employeeController;
    private final RequestController requestController;
    private final StatisticsController statisticsController;
    private final ExportController exportController;
    private final SeedDataService seedDataService;

    public ConsoleApp(ConsoleIO io,
                      EmployeeController employeeController,
                      RequestController requestController,
                      StatisticsController statisticsController,
                      ExportController exportController,
                      SeedDataService seedDataService) {
        this.io = io;
        this.employeeController = employeeController;
        this.requestController = requestController;
        this.statisticsController = statisticsController;
        this.exportController = exportController;
        this.seedDataService = seedDataService;
    }

    public void run() {
        printBanner();
        try {
            boolean running = true;
            while (running) {
                printMainMenu();
                int choice = io.readIntInRange("Выбор", 0, 5);
                switch (choice) {
                    case 1 -> employeesMenu();
                    case 2 -> requestsMenu();
                    case 3 -> statisticsMenu();
                    case 4 -> exportMenu();
                    case 5 -> handle(this::seedDemoData);
                    case 0 -> running = false;
                }
            }
        } catch (InputClosedException e) {
            io.println();
            io.println("Ввод завершён. Завершение работы.");
        } finally {
            io.println("До свидания!");
        }
    }

    private void printBanner() {
        io.println("============================================================");
        io.println("  OFFICE SUPPLIES MANAGEMENT — КР №1 (Java + JDBC)");
        io.println("  Система управления заявками на офисные материалы");
        io.println("============================================================");
    }

    private void printMainMenu() {
        io.blank();
        io.println("Главное меню");
        io.println("  1. Сотрудники");
        io.println("  2. Заявки");
        io.println("  3. Статистика");
        io.println("  4. Экспорт в Excel");
        io.println("  5. Демонстрационные данные");
        io.println("  0. Выход");
    }

    // ==================== Сотрудники ====================

    private void employeesMenu() {
        while (true) {
            io.blank();
            io.println("Сотрудники");
            io.println("  1. Все сотрудники");
            io.println("  2. Поиск и фильтрация");
            io.println("  3. Добавить сотрудника");
            io.println("  4. Редактировать сотрудника");
            io.println("  5. Активировать / деактивировать");
            io.println("  6. Удалить сотрудника");
            io.println("  0. Назад");
            int choice = io.readIntInRange("Выбор", 0, 6);
            switch (choice) {
                case 1 -> handle(this::showAllEmployees);
                case 2 -> handle(this::searchEmployees);
                case 3 -> handle(this::createEmployee);
                case 4 -> handle(this::editEmployee);
                case 5 -> handle(this::toggleEmployee);
                case 6 -> handle(this::deleteEmployee);
                case 0 -> {
                    return;
                }
            }
        }
    }

    private void showAllEmployees() {
        printEmployees(employeeController.findAll(EmployeeFilter.all()));
    }

    private void searchEmployees() {
        EmployeeFilter filter = promptEmployeeFilter();
        printEmployees(employeeController.findAll(filter));
    }

    private void createEmployee() {
        EmployeeInput input = promptEmployeeInput(null);
        Employee created = employeeController.create(input);
        io.success("Сотрудник добавлен: #" + created.id() + ", " + created.fullName());
    }

    private void editEmployee() {
        long id = io.readPositiveLong("ID сотрудника");
        Employee current = employeeController.get(id);
        io.println("Текущие данные: #" + current.id() + ", " + current.fullName()
                + ", " + current.email());
        EmployeeInput input = promptEmployeeInput(current);
        employeeController.update(id, input);
        io.success("Данные сотрудника обновлены.");
    }

    private void toggleEmployee() {
        long id = io.readPositiveLong("ID сотрудника");
        Employee employee = employeeController.get(id);
        boolean newActive = !employee.active();
        String action = newActive ? "активировать" : "деактивировать";
        io.println("Сотрудник: " + employee.fullName() + " ("
                + (employee.active() ? "активен" : "неактивен") + ")");
        if (!io.confirm("Вы действительно хотите " + action + " сотрудника?")) {
            io.println("Операция отменена.");
            return;
        }
        employeeController.setActive(id, newActive);
        io.success(newActive ? "Сотрудник активирован." : "Сотрудник деактивирован.");
    }

    private void deleteEmployee() {
        long id = io.readPositiveLong("ID сотрудника");
        Employee employee = employeeController.get(id);
        io.println("Сотрудник: #" + employee.id() + ", " + employee.fullName()
                + ", " + employee.department());
        if (!io.confirm("Удалить сотрудника без возможности восстановления?")) {
            io.println("Операция отменена.");
            return;
        }
        employeeController.delete(id);
        io.success("Сотрудник удалён.");
    }

    private EmployeeInput promptEmployeeInput(Employee current) {
        String fullName = io.readLineWithDefault("ФИО", current == null ? "" : current.fullName());
        String email = io.readLineWithDefault("Email", current == null ? "" : current.email());
        String department = io.readLineWithDefault("Отдел", current == null ? "" : current.department());
        String position = io.readLineWithDefault("Должность", current == null ? "" : current.position());
        return new EmployeeInput(fullName, email, department, position);
    }

    private EmployeeFilter promptEmployeeFilter() {
        String query = io.readOptionalLine("Поиск по ФИО, email, отделу или должности");
        int activeChoice = io.readIntInRange(
                "Активность: 0 — все, 1 — активные, 2 — неактивные", 0, 2);
        Boolean active = switch (activeChoice) {
            case 1 -> Boolean.TRUE;
            case 2 -> Boolean.FALSE;
            default -> null;
        };

        EmployeeSortField[] sortFields = EmployeeSortField.values();
        io.println("Сортировка:");
        for (int i = 0; i < sortFields.length; i++) {
            io.println("  " + (i + 1) + ". " + sortFields[i].displayName());
        }
        int sortChoice = io.readIntWithDefault("Поле сортировки", 1, 1, sortFields.length);
        int directionChoice = io.readIntInRange("Направление: 1 — по возрастанию, 2 — по убыванию", 1, 2);
        SortDirection direction = directionChoice == 2 ? SortDirection.DESC : SortDirection.ASC;
        return new EmployeeFilter(query, active, sortFields[sortChoice - 1], direction);
    }

    private void printEmployees(List<Employee> employees) {
        if (employees.isEmpty()) {
            io.println("Сотрудники не найдены.");
            return;
        }
        int[] widths = {5, 32, 28, 24, 24, 9};
        List<String[]> rows = employees.stream()
                .map(employee -> new String[]{
                        String.valueOf(employee.id()),
                        employee.fullName(),
                        employee.email(),
                        employee.department(),
                        employee.position(),
                        employee.active() ? "да" : "нет"
                })
                .toList();
        io.println("Найдено сотрудников: " + employees.size());
        printTable(new String[]{"ID", "ФИО", "Email", "Отдел", "Должность", "Активен"},
                widths, rows);
    }

    // ==================== Заявки ====================

    private void requestsMenu() {
        while (true) {
            io.blank();
            io.println("Заявки");
            io.println("  1. Последние заявки");
            io.println("  2. Поиск и фильтрация");
            io.println("  3. Просмотр заявки");
            io.println("  4. Создать заявку");
            io.println("  5. Изменить дату / комментарий");
            io.println("  6. Управление позициями");
            io.println("  7. Изменить статус");
            io.println("  8. Удалить заявку");
            io.println("  0. Назад");
            int choice = io.readIntInRange("Выбор", 0, 8);
            switch (choice) {
                case 1 -> handle(() -> printRequests(requestController.findAll(RequestFilter.all())));
                case 2 -> handle(this::searchRequests);
                case 3 -> handle(this::viewRequest);
                case 4 -> handle(this::createRequest);
                case 5 -> handle(this::editRequestHeader);
                case 6 -> handle(this::manageItems);
                case 7 -> handle(this::changeRequestStatus);
                case 8 -> handle(this::deleteRequest);
                case 0 -> {
                    return;
                }
            }
        }
    }

    private void searchRequests() {
        RequestFilter filter = promptRequestFilter();
        printRequests(requestController.findAll(filter));
    }

    private void viewRequest() {
        long id = io.readPositiveLong("ID заявки");
        printRequestDetails(requestController.get(id));
    }

    private void createRequest() {
        List<Employee> activeEmployees = employeeController.findActive();
        if (activeEmployees.isEmpty()) {
            io.warn("Нет активных сотрудников. Сначала добавьте или активируйте сотрудника.");
            return;
        }
        io.println("Доступные активные сотрудники:");
        printEmployees(activeEmployees);

        long employeeId = io.readPositiveLong("ID сотрудника для заявки");
        Employee employee = employeeController.get(employeeId);
        if (!employee.active()) {
            throw new BusinessException("Нельзя создать заявку для неактивного сотрудника.");
        }

        LocalDate requestDate = io.readDate("Дата заявки (Enter — сегодня)", LocalDate.now());
        String comment = io.readOptionalLine("Комментарий");

        List<SupplyItemInput> items = new ArrayList<>();
        while (true) {
            io.println("Позиция №" + (items.size() + 1));
            items.add(promptItemInput(null));
            if (items.size() >= 100) {
                io.println("Достигнут максимум из 100 позиций.");
                break;
            }
            if (!io.confirm("Добавить ещё позицию?")) {
                break;
            }
        }

        SupplyRequest created = requestController.create(
                new RequestInput(employeeId, requestDate, comment, items));
        io.success("Создана заявка №" + created.id() + " на сумму "
                + io.formatMoney(created.total()) + ".");
        printRequestDetails(created);
    }

    private void editRequestHeader() {
        long id = io.readPositiveLong("ID заявки");
        SupplyRequest request = requestController.get(id);
        if (!request.status().isEditable()) {
            io.warn("Изменять дату и комментарий можно только в новой заявке. "
                    + "Текущий статус: «" + request.status().displayName() + "».");
            return;
        }
        io.println("Текущая дата: " + io.formatDate(request.requestDate()));
        io.println("Текущий комментарий: " + (request.comment() == null ? "—" : request.comment()));
        LocalDate date = io.readDate("Дата заявки (Enter — оставить текущей)", request.requestDate());
        String commentInput = io.readLineWithDefault(
                "Комментарий (\"-\" — очистить)", request.comment() == null ? "" : request.comment());
        String comment = "-".equals(commentInput) ? null : commentInput;
        requestController.updateHeader(id, date, comment);
        io.success("Заявка №" + id + " обновлена.");
    }

    private void manageItems() {
        long requestId = io.readPositiveLong("ID заявки");
        SupplyRequest request = requestController.get(requestId);
        printRequestDetails(request);
        if (!request.status().isEditable()) {
            io.warn("Позиции можно изменять только в новой заявке.");
            return;
        }

        while (true) {
            io.blank();
            io.println("Позиции заявки №" + requestId);
            io.println("  1. Добавить позицию");
            io.println("  2. Редактировать позицию");
            io.println("  3. Удалить позицию");
            io.println("  0. Назад");
            int choice = io.readIntInRange("Выбор", 0, 3);
            switch (choice) {
                case 1 -> handle(() -> addItemToRequest(requestId));
                case 2 -> handle(() -> editItemOfRequest(requestId));
                case 3 -> handle(() -> deleteItemOfRequest(requestId));
                case 0 -> {
                    return;
                }
            }
        }
    }

    private void addItemToRequest(long requestId) {
        SupplyItemInput input = promptItemInput(null);
        SupplyItem item = requestController.addItem(requestId, input);
        io.success("Позиция добавлена: #" + item.id() + ", " + item.name() + ", "
                + io.formatMoney(item.lineTotal()) + ".");
    }

    private void editItemOfRequest(long requestId) {
        SupplyRequest request = requestController.get(requestId);
        printItems(request);
        long itemId = io.readPositiveLong("ID позиции");
        SupplyItem current = findItem(request, itemId);
        SupplyItemInput input = promptItemInput(current);
        requestController.updateItem(requestId, itemId, input);
        io.success("Позиция №" + itemId + " обновлена.");
    }

    private void deleteItemOfRequest(long requestId) {
        SupplyRequest request = requestController.get(requestId);
        printItems(request);
        long itemId = io.readPositiveLong("ID позиции");
        SupplyItem item = findItem(request, itemId);
        if (!io.confirm("Удалить позицию «" + item.name() + "»?")) {
            io.println("Операция отменена.");
            return;
        }
        requestController.deleteItem(requestId, itemId);
        io.success("Позиция удалена.");
    }

    private void changeRequestStatus() {
        long requestId = io.readPositiveLong("ID заявки");
        SupplyRequest request = requestController.get(requestId);
        io.println("Заявка №" + requestId + ": «" + request.status().displayName() + "»");
        List<RequestStatus> targets = new ArrayList<>(request.status().allowedTransitions());
        if (targets.isEmpty()) {
            io.warn("Заявка находится в конечном статусе, переходы недоступны.");
            return;
        }
        io.println("Доступные переходы:");
        for (int i = 0; i < targets.size(); i++) {
            io.println("  " + (i + 1) + ". " + targets.get(i).displayName());
        }
        int choice = io.readIntInRange("Новый статус (0 — отмена)", 0, targets.size());
        if (choice == 0) {
            io.println("Операция отменена.");
            return;
        }
        RequestStatus target = targets.get(choice - 1);
        if (!io.confirm("Изменить статус на «" + target.displayName() + "»?")) {
            io.println("Операция отменена.");
            return;
        }
        requestController.changeStatus(requestId, target);
        io.success("Статус заявки №" + requestId + " изменён на «" + target.displayName() + "».");
    }

    private void deleteRequest() {
        long requestId = io.readPositiveLong("ID заявки");
        SupplyRequest request = requestController.get(requestId);
        io.println("Заявка №" + request.id() + " от " + io.formatDate(request.requestDate())
                + ", " + request.status().displayName() + ", " + io.formatMoney(request.total()));
        if (!io.confirm("Удалить заявку вместе со всеми позициями?")) {
            io.println("Операция отменена.");
            return;
        }
        requestController.delete(requestId);
        io.success("Заявка удалена.");
    }

    private RequestFilter promptRequestFilter() {
        String query = io.readOptionalLine(
                "Поиск по сотруднику, email, комментарию, позиции или категории");
        RequestStatus status = promptStatusOptional();
        Long employeeId = io.readOptionalPositiveLong("ID сотрудника (Enter — все)");
        LocalDate dateFrom = io.readOptionalDate("Дата заявки с");
        LocalDate dateTo = io.readOptionalDate("Дата заявки по");
        if (dateFrom != null && dateTo != null && dateFrom.isAfter(dateTo)) {
            throw new ValidationException("Дата начала не может быть позже даты окончания.");
        }
        BigDecimal minTotal = io.readOptionalDecimal("Минимальная сумма заявки");
        BigDecimal maxTotal = io.readOptionalDecimal("Максимальная сумма заявки");
        if (minTotal != null && maxTotal != null && minTotal.compareTo(maxTotal) > 0) {
            throw new ValidationException("Минимальная сумма не может быть больше максимальной.");
        }

        RequestSortField[] sortFields = RequestSortField.values();
        io.println("Сортировка:");
        for (int i = 0; i < sortFields.length; i++) {
            io.println("  " + (i + 1) + ". " + sortFields[i].displayName());
        }
        int sortChoice = io.readIntWithDefault("Поле сортировки", 1, 1, sortFields.length);
        int directionChoice = io.readIntWithDefault(
                "Направление: 1 — по возрастанию, 2 — по убыванию", 2, 1, 2);
        SortDirection direction = directionChoice == 2 ? SortDirection.DESC : SortDirection.ASC;

        return new RequestFilter(query, status, employeeId, dateFrom, dateTo, minTotal, maxTotal,
                sortFields[sortChoice - 1], direction);
    }

    private RequestStatus promptStatusOptional() {
        RequestStatus[] statuses = RequestStatus.values();
        io.println("Статус:");
        io.println("  0. Все");
        for (int i = 0; i < statuses.length; i++) {
            io.println("  " + (i + 1) + ". " + statuses[i].displayName());
        }
        int choice = io.readIntInRange("Статус", 0, statuses.length);
        return choice == 0 ? null : statuses[choice - 1];
    }

    private SupplyItemInput promptItemInput(SupplyItem current) {
        String name = io.readLineWithDefault("Наименование позиции",
                current == null ? "" : current.name());
        String category = io.readLineWithDefault("Категория",
                current == null ? "" : current.category());
        int quantity = current == null
                ? io.readIntInRange("Количество", 1, 100_000)
                : io.readIntWithDefault("Количество", current.quantity(), 1, 100_000);
        String unit = io.readLineWithDefault("Единица измерения",
                current == null ? "шт." : current.unit());
        BigDecimal price;
        if (current == null) {
            price = io.readDecimal("Цена за единицу, ₽");
        } else {
            BigDecimal entered = io.readOptionalDecimal(
                    "Цена за единицу [" + current.unitPrice().toPlainString() + "], ₽");
            price = entered == null ? current.unitPrice() : entered;
        }
        return new SupplyItemInput(name, category, quantity, unit, price);
    }

    private void printRequests(List<RequestSummary> requests) {
        if (requests.isEmpty()) {
            io.println("Заявки не найдены.");
            return;
        }
        int[] widths = {5, 11, 30, 22, 14, 6, 14};
        List<String[]> rows = requests.stream()
                .map(request -> new String[]{
                        String.valueOf(request.id()),
                        io.formatDate(request.requestDate()),
                        request.employeeName(),
                        request.employeeDepartment(),
                        request.status().displayName(),
                        String.valueOf(request.itemCount()),
                        io.formatMoney(request.total())
                })
                .toList();
        BigDecimal total = requests.stream()
                .map(RequestSummary::total)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        io.println("Найдено заявок: " + requests.size() + ", общая сумма: " + io.formatMoney(total));
        printTable(new String[]{"ID", "Дата", "Сотрудник", "Отдел", "Статус", "Поз.", "Сумма"},
                widths, rows);
    }

    private void printRequestDetails(SupplyRequest request) {
        io.blank();
        io.println("Заявка №" + request.id());
        io.println("  Дата:        " + io.formatDate(request.requestDate()));
        io.println("  Сотрудник:   " + request.employeeName() + " (" + request.employeeDepartment() + ")");
        io.println("  Статус:      " + request.status().displayName());
        io.println("  Комментарий: " + (request.comment() == null ? "—" : request.comment()));
        io.println("  Создана:     " + io.formatDateTime(request.createdAt()));
        io.println("  Изменена:    " + io.formatDateTime(request.updatedAt()));
        io.println("  Итого:       " + io.formatMoney(request.total()));
        printItems(request);
        io.println("  Допустимые переходы: " + request.status().allowedTransitionsText()
                + (request.status().isTerminal() ? " (конечный статус)" : ""));
    }

    private void printItems(SupplyRequest request) {
        if (request.items().isEmpty()) {
            io.println("  Позиции отсутствуют.");
            return;
        }
        int[] widths = {5, 36, 26, 9, 7, 14, 14};
        List<String[]> rows = request.items().stream()
                .map(item -> new String[]{
                        String.valueOf(item.id()),
                        item.name(),
                        item.category(),
                        String.valueOf(item.quantity()),
                        item.unit(),
                        io.formatMoney(item.unitPrice()),
                        io.formatMoney(item.lineTotal())
                })
                .toList();
        printTable(new String[]{"ID", "Наименование", "Категория", "Кол-во", "Ед.", "Цена", "Сумма"},
                widths, rows);
    }

    private SupplyItem findItem(SupplyRequest request, long itemId) {
        return request.items().stream()
                .filter(item -> item.id() == itemId)
                .findFirst()
                .orElseThrow(() -> new EntityNotFoundException(
                        "Позиция с ID " + itemId + " не найдена в заявке №" + request.id() + "."));
    }

    // ==================== Статистика ====================

    private void statisticsMenu() {
        while (true) {
            io.blank();
            io.println("Статистика");
            io.println("  1. Общая сводка");
            io.println("  2. По статусам");
            io.println("  3. Топ категорий");
            io.println("  4. Топ сотрудников");
            io.println("  5. По месяцам");
            io.println("  0. Назад");
            int choice = io.readIntInRange("Выбор", 0, 5);
            switch (choice) {
                case 1 -> handle(this::showOverallStats);
                case 2 -> handle(this::showStatusStats);
                case 3 -> handle(() -> showCategoryStats(
                        io.readIntWithDefault("Сколько категорий вывести", 10, 1, 50)));
                case 4 -> handle(() -> showEmployeeStats(
                        io.readIntWithDefault("Сколько сотрудников вывести", 10, 1, 50)));
                case 5 -> handle(() -> showMonthlyStats(
                        io.readIntWithDefault("За сколько последних месяцев", 12, 1, 60)));
                case 0 -> {
                    return;
                }
            }
        }
    }

    private void showOverallStats() {
        OverallStats stats = statisticsController.overall();
        io.blank();
        io.println("Общая сводка");
        io.println("  Сотрудников:                 " + stats.employeeCount()
                + " (активных: " + stats.activeEmployeeCount() + ")");
        io.println("  Заявок:                      " + stats.requestCount());
        io.println("  Позиций заявок:              " + stats.itemCount());
        io.println("  Общая стоимость позиций:     " + io.formatMoney(stats.totalAmount()));
        io.println("  Средняя сумма заявки:        " + io.formatMoney(stats.averageRequestAmount()));
    }

    private void showStatusStats() {
        List<StatusStat> stats = statisticsController.byStatus();
        int[] widths = {16, 12, 18};
        List<String[]> rows = stats.stream()
                .map(stat -> new String[]{
                        stat.status().displayName(),
                        String.valueOf(stat.requestCount()),
                        io.formatMoney(stat.totalAmount())
                })
                .toList();
        io.println("Статистика по статусам");
        printTable(new String[]{"Статус", "Заявок", "Сумма"}, widths, rows);
    }

    private void showCategoryStats(int limit) {
        List<CategoryStat> stats = statisticsController.topCategories(limit);
        if (stats.isEmpty()) {
            io.println("Данных по категориям нет.");
            return;
        }
        int[] widths = {30, 10, 12, 18};
        List<String[]> rows = stats.stream()
                .map(stat -> new String[]{
                        stat.category(),
                        String.valueOf(stat.itemLineCount()),
                        String.valueOf(stat.totalQuantity()),
                        io.formatMoney(stat.totalAmount())
                })
                .toList();
        io.println("Топ категорий по стоимости");
        printTable(new String[]{"Категория", "Позиций", "Кол-во", "Сумма"}, widths, rows);
    }

    private void showEmployeeStats(int limit) {
        List<EmployeeStat> stats = statisticsController.topEmployees(limit);
        if (stats.isEmpty()) {
            io.println("Данных по сотрудникам нет.");
            return;
        }
        int[] widths = {5, 32, 24, 12, 18};
        List<String[]> rows = stats.stream()
                .map(stat -> new String[]{
                        String.valueOf(stat.employeeId()),
                        stat.employeeName(),
                        stat.department(),
                        String.valueOf(stat.requestCount()),
                        io.formatMoney(stat.totalAmount())
                })
                .toList();
        io.println("Топ сотрудников по стоимости заявок");
        printTable(new String[]{"ID", "Сотрудник", "Отдел", "Заявок", "Сумма"}, widths, rows);
    }

    private void showMonthlyStats(int months) {
        List<MonthlyStat> stats = statisticsController.monthly(months);
        int[] widths = {10, 12, 18};
        List<String[]> rows = stats.stream()
                .map(stat -> new String[]{
                        io.formatMonth(stat.month()),
                        String.valueOf(stat.requestCount()),
                        io.formatMoney(stat.totalAmount())
                })
                .toList();
        io.println("Статистика по месяцам");
        printTable(new String[]{"Месяц", "Заявок", "Сумма"}, widths, rows);
    }

    // ==================== Экспорт и демо-данные ====================

    private void exportMenu() {
        while (true) {
            io.blank();
            io.println("Экспорт в Excel");
            io.println("  1. Экспортировать все заявки");
            io.println("  2. Экспортировать с фильтром");
            io.println("  0. Назад");
            int choice = io.readIntInRange("Выбор", 0, 2);
            switch (choice) {
                case 1 -> handle(() -> exportRequests(RequestFilter.all()));
                case 2 -> handle(() -> exportRequests(promptRequestFilter()));
                case 0 -> {
                    return;
                }
            }
        }
    }

    private void exportRequests(RequestFilter filter) {
        Path file = exportController.exportRequests(filter);
        io.success("Excel-файл сохранён: " + file.toAbsolutePath());
    }

    private void seedDemoData() {
        io.println("Демонстрационные данные добавляются только в пустую базу.");
        if (!io.confirm("Добавить сотрудников, заявки и позиции?")) {
            io.println("Операция отменена.");
            return;
        }
        SeedDataService.SeedResult result = seedDataService.seed();
        io.success("Добавлено: сотрудников — " + result.employees()
                + ", заявок — " + result.requests()
                + ", позиций — " + result.items() + ".");
    }

    // ==================== Вспомогательные методы ====================

    private void handle(Runnable action) {
        try {
            action.run();
        } catch (InputClosedException e) {
            throw e;
        } catch (AppException e) {
            io.error(e.getMessage());
        } catch (RuntimeException e) {
            LOGGER.error("Непредвиденная ошибка", e);
            io.error("Непредвиденная ошибка: " + e.getMessage());
        }
    }

    private void printTable(String[] headers, int[] widths, List<String[]> rows) {
        io.println(separator(widths));
        io.println(formatRow(headers, widths));
        io.println(separator(widths));
        for (String[] row : rows) {
            io.println(formatRow(row, widths));
        }
        io.println(separator(widths));
    }

    private static String formatRow(String[] values, int[] widths) {
        StringBuilder line = new StringBuilder("|");
        for (int i = 0; i < widths.length; i++) {
            String value = i < values.length ? values[i] : "";
            line.append(' ')
                    .append(padRight(ConsoleIO.truncate(value, widths[i]), widths[i]))
                    .append(" |");
        }
        return line.toString();
    }

    private static String separator(int[] widths) {
        StringBuilder line = new StringBuilder();
        Arrays.stream(widths).forEach(width -> line.append('+').append("-".repeat(width + 2)));
        return line.append('+').toString();
    }

    private static String padRight(String value, int width) {
        if (value.length() >= width) {
            return value;
        }
        return value + " ".repeat(width - value.length());
    }
}
