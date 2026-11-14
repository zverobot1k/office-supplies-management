package com.office.supplies.ui.javafx;

import com.office.supplies.controller.EmployeeController;
import com.office.supplies.model.Employee;
import com.office.supplies.model.EmployeeFilter;
import com.office.supplies.model.EmployeeSortField;
import com.office.supplies.model.SortDirection;
import com.office.supplies.ui.javafx.support.Alerts;
import com.office.supplies.ui.javafx.support.UiComponents;
import com.office.supplies.ui.javafx.support.UiOption;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

/**
 * Вкладка справочника сотрудников: поиск, сортировка и CRUD-операции.
 */
public final class EmployeesView {

    private final EmployeeController employeeController;
    private final Consumer<String> statusSink;
    private final Runnable onEmployeesChanged;

    private final TextField queryField = new TextField();
    private final ComboBox<UiOption<Boolean>> activeBox = new ComboBox<>();
    private final ComboBox<UiOption<EmployeeSortField>> sortBox = new ComboBox<>();
    private final ComboBox<UiOption<SortDirection>> directionBox = new ComboBox<>();
    private final TableView<Employee> table = new TableView<>();
    private final Label summaryLabel = new Label();
    private final Button editButton = new Button("Редактировать");
    private final Button toggleButton = new Button("Деактивировать");
    private final Button deleteButton = new Button("Удалить");

    public EmployeesView(EmployeeController employeeController,
                         Consumer<String> statusSink,
                         Runnable onEmployeesChanged) {
        this.employeeController = employeeController;
        this.statusSink = statusSink;
        this.onEmployeesChanged = onEmployeesChanged;
        configureTable();
        configureButtons();
    }

    public Node build() {
        queryField.setPromptText("ФИО, email, отдел или должность");
        queryField.setPrefWidth(300);
        queryField.setOnAction(event -> search());

        activeBox.getItems().setAll(
                new UiOption<>("Все сотрудники", null),
                new UiOption<>("Только активные", Boolean.TRUE),
                new UiOption<>("Только неактивные", Boolean.FALSE));
        activeBox.getSelectionModel().selectFirst();
        activeBox.setPrefWidth(170);

        sortBox.getItems().setAll(Arrays.stream(EmployeeSortField.values())
                .map(field -> new UiOption<>(field.displayName(), field))
                .toList());
        sortBox.getSelectionModel().selectFirst();
        sortBox.setPrefWidth(180);

        directionBox.getItems().setAll(
                new UiOption<>("По возрастанию", SortDirection.ASC),
                new UiOption<>("По убыванию", SortDirection.DESC));
        directionBox.getSelectionModel().selectFirst();
        directionBox.setPrefWidth(160);

        Button searchButton = new Button("Найти");
        searchButton.getStyleClass().add("primary-button");
        searchButton.setOnAction(event -> search());
        Button resetButton = new Button("Сбросить");
        resetButton.getStyleClass().add("secondary-button");
        resetButton.setOnAction(event -> resetFilters());

        HBox filters = new HBox(14,
                UiComponents.field("Поиск", queryField),
                UiComponents.field("Активность", activeBox),
                UiComponents.field("Сортировка", sortBox),
                UiComponents.field("Направление", directionBox),
                alignBottom(searchButton),
                alignBottom(resetButton));
        filters.setAlignment(Pos.BOTTOM_LEFT);
        filters.getStyleClass().add("filter-bar");
        HBox.setHgrow(queryField, Priority.ALWAYS);

        Button addButton = new Button("+ Добавить сотрудника");
        addButton.getStyleClass().add("primary-button");
        addButton.setOnAction(event -> createEmployee());
        Button refreshButton = new Button("Обновить");
        refreshButton.getStyleClass().add("ghost-button");
        refreshButton.setOnAction(event -> refresh());

        HBox toolbar = new HBox(10, addButton, editButton, toggleButton, deleteButton,
                refreshButton, UiComponents.spacer(), summaryLabel);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        VBox root = new VBox(14,
                UiComponents.sectionTitle("Сотрудники"),
                filters,
                toolbar,
                table,
                UiComponents.hint("Удалить можно только сотрудника без заявок. "
                        + "Для сохранения истории используйте деактивацию."));
        root.getStyleClass().add("view-content");
        root.setPadding(new Insets(18));
        VBox.setVgrow(table, Priority.ALWAYS);

        table.getSelectionModel().selectedItemProperty().addListener(
                (observable, oldValue, newValue) -> updateButtons(newValue));
        return root;
    }

    public void refresh() {
        refreshAndSelect(selectedId());
    }

    public Employee selectedEmployee() {
        return table.getSelectionModel().getSelectedItem();
    }

    public void selectEmployee(long id) {
        refreshAndSelect(id);
    }

    private void refreshAndSelect(Long employeeId) {
        try {
            List<Employee> employees = employeeController.findAll(currentFilter());
            table.getItems().setAll(employees);
            if (employeeId != null) {
                employees.stream()
                        .filter(employee -> employee.id() == employeeId)
                        .findFirst()
                        .ifPresent(employee -> table.getSelectionModel().select(employee));
            }
            if (table.getSelectionModel().getSelectedItem() == null && !employees.isEmpty()) {
                table.getSelectionModel().selectFirst();
            }
            summaryLabel.setText("Найдено: " + employees.size());
            statusSink.accept("Сотрудники: " + employees.size() + " записей.");
        } catch (RuntimeException e) {
            Alerts.error(window(), "Не удалось загрузить сотрудников", e);
        }
    }

    private EmployeeFilter currentFilter() {
        UiOption<Boolean> active = activeBox.getValue();
        UiOption<EmployeeSortField> sort = sortBox.getValue();
        UiOption<SortDirection> direction = directionBox.getValue();
        return new EmployeeFilter(
                queryField.getText(),
                active == null ? null : active.value(),
                sort == null ? EmployeeSortField.FULL_NAME : sort.value(),
                direction == null ? SortDirection.ASC : direction.value());
    }

    private void search() {
        refreshAndSelect(null);
    }

    private void resetFilters() {
        queryField.clear();
        activeBox.getSelectionModel().selectFirst();
        sortBox.getSelectionModel().selectFirst();
        directionBox.getSelectionModel().selectFirst();
        search();
    }

    private void createEmployee() {
        new EmployeeDialog(window(), null, employeeController::create)
                .showAndWait()
                .ifPresent(created -> {
                    refreshAndSelect(created.id());
                    onEmployeesChanged.run();
                    statusSink.accept("Сотрудник добавлен: " + created.fullName());
                });
    }

    private void editEmployee() {
        Employee current = selectedEmployee();
        if (current == null) {
            return;
        }
        new EmployeeDialog(window(), current, input -> employeeController.update(current.id(), input))
                .showAndWait()
                .ifPresent(updated -> {
                    refreshAndSelect(updated.id());
                    onEmployeesChanged.run();
                    statusSink.accept("Сотрудник обновлён: " + updated.fullName());
                });
    }

    private void toggleEmployee() {
        Employee current = selectedEmployee();
        if (current == null) {
            return;
        }
        boolean activate = !current.active();
        String action = activate ? "активировать" : "деактивировать";
        if (!Alerts.confirm(window(), action.substring(0, 1).toUpperCase() + action.substring(1)
                        + " сотрудника?",
                current.fullName() + (activate
                        ? " сможет создавать новые заявки."
                        : " не сможет создавать новые заявки, история сохранится."),
                activate ? "Активировать" : "Деактивировать")) {
            return;
        }
        try {
            employeeController.setActive(current.id(), activate);
            refreshAndSelect(current.id());
            onEmployeesChanged.run();
            statusSink.accept("Сотрудник " + (activate ? "активирован" : "деактивирован")
                    + ": " + current.fullName());
        } catch (RuntimeException e) {
            Alerts.error(window(), "Не удалось изменить статус сотрудника", e);
        }
    }

    private void deleteEmployee() {
        Employee current = selectedEmployee();
        if (current == null) {
            return;
        }
        if (!Alerts.confirm(window(), "Удалить сотрудника?",
                current.fullName() + " будет удалён без возможности восстановления. "
                        + "Если у сотрудника есть заявки, удаление будет запрещено.",
                "Удалить")) {
            return;
        }
        try {
            employeeController.delete(current.id());
            refreshAndSelect(null);
            onEmployeesChanged.run();
            statusSink.accept("Сотрудник удалён: " + current.fullName());
        } catch (RuntimeException e) {
            Alerts.error(window(), "Не удалось удалить сотрудника", e);
        }
    }

    private void configureTable() {
        TableColumn<Employee, Number> idColumn =
                UiComponents.numberColumn("ID", 60, Employee::id);
        TableColumn<Employee, String> nameColumn =
                UiComponents.textColumn("ФИО", 240, Employee::fullName);
        TableColumn<Employee, String> emailColumn =
                UiComponents.textColumn("Email", 220, Employee::email);
        TableColumn<Employee, String> departmentColumn =
                UiComponents.textColumn("Отдел", 160, Employee::department);
        TableColumn<Employee, String> positionColumn =
                UiComponents.textColumn("Должность", 160, Employee::position);
        TableColumn<Employee, Boolean> activeColumn =
                UiComponents.activeColumn("Статус", 110, Employee::active);
        TableColumn<Employee, java.time.LocalDateTime> createdColumn =
                UiComponents.dateTimeColumn("Добавлен", 145, Employee::createdAt);

        table.getColumns().setAll(List.of(idColumn, nameColumn, emailColumn,
                departmentColumn, positionColumn, activeColumn, createdColumn));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setItems(FXCollections.observableArrayList());
        table.setPlaceholder(UiComponents.hint("Сотрудники не найдены"));
        table.setRowFactory(view -> {
            TableRow<Employee> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) {
                    table.getSelectionModel().select(row.getItem());
                    editEmployee();
                }
            });
            return row;
        });
    }

    private void configureButtons() {
        editButton.getStyleClass().add("secondary-button");
        editButton.setOnAction(event -> editEmployee());
        toggleButton.getStyleClass().add("secondary-button");
        toggleButton.setOnAction(event -> toggleEmployee());
        deleteButton.getStyleClass().add("danger-button");
        deleteButton.setOnAction(event -> deleteEmployee());
        updateButtons(null);
    }

    private void updateButtons(Employee selected) {
        boolean empty = selected == null;
        editButton.setDisable(empty);
        toggleButton.setDisable(empty);
        deleteButton.setDisable(empty);
        toggleButton.setText(selected != null && selected.active()
                ? "Деактивировать" : "Активировать");
    }

    private Long selectedId() {
        Employee selected = selectedEmployee();
        return selected == null ? null : selected.id();
    }

    private Window window() {
        return table.getScene() == null ? null : table.getScene().getWindow();
    }

    static Node alignBottom(Node node) {
        VBox box = new VBox(node);
        box.setAlignment(Pos.BOTTOM_LEFT);
        return box;
    }
}
