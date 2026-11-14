package com.office.supplies.ui.javafx;

import com.office.supplies.controller.EmployeeController;
import com.office.supplies.controller.RequestController;
import com.office.supplies.exception.ValidationException;
import com.office.supplies.model.Employee;
import com.office.supplies.model.RequestInput;
import com.office.supplies.model.SupplyItemInput;
import com.office.supplies.model.SupplyRequest;
import com.office.supplies.ui.javafx.support.Alerts;
import com.office.supplies.ui.javafx.support.Formats;
import com.office.supplies.ui.javafx.support.UiComponents;
import com.office.supplies.ui.javafx.support.UiStyles;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import javafx.util.StringConverter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

/**
 * Диалог создания заявки: сотрудник, дата, комментарий и набор позиций.
 */
public final class RequestDialog extends Dialog<SupplyRequest> {

    private final ObservableList<SupplyItemInput> items = FXCollections.observableArrayList();
    private final ComboBox<Employee> employeeBox = new ComboBox<>();
    private final DatePicker datePicker = new DatePicker(LocalDate.now());
    private final TextArea commentArea = new TextArea();
    private final TableView<SupplyItemInput> itemsTable = new TableView<>(items);
    private final Label totalLabel = new Label(Formats.money(BigDecimal.ZERO));
    private final Button editButton = new Button("Изменить");
    private final Button removeButton = new Button("Удалить");

    private final RequestController requestController;

    public RequestDialog(Window owner,
                         EmployeeController employeeController,
                         RequestController requestController) {
        this.requestController = requestController;
        initOwner(owner);
        setTitle("Новая заявка");
        setHeaderText("Создание заявки на офисные материалы");
        getDialogPane().getButtonTypes().addAll(
                new ButtonType("Создать заявку", ButtonBar.ButtonData.OK_DONE),
                new ButtonType("Отмена", ButtonBar.ButtonData.CANCEL_CLOSE));
        UiStyles.apply(getDialogPane());

        List<Employee> activeEmployees = employeeController.findActive();
        employeeBox.getItems().setAll(activeEmployees);
        employeeBox.setPromptText("Выберите сотрудника");
        employeeBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(Employee employee) {
                return employee == null ? "" : employee.fullName() + " — " + employee.department();
            }

            @Override
            public Employee fromString(String string) {
                return null;
            }
        });
        if (!activeEmployees.isEmpty()) {
            employeeBox.getSelectionModel().selectFirst();
        }

        datePicker.setConverter(UiComponents.dateConverter());
        datePicker.setPromptText("дд.мм.гггг");
        datePicker.setValue(LocalDate.now());
        commentArea.setPromptText("Например, для оснащения нового рабочего места");
        commentArea.setPrefRowCount(3);
        commentArea.setWrapText(true);

        GridPane headerGrid = new GridPane();
        headerGrid.setHgap(16);
        headerGrid.setVgap(14);
        headerGrid.add(UiComponents.field("Сотрудник", employeeBox), 0, 0, 2, 1);
        headerGrid.add(UiComponents.field("Дата заявки", datePicker), 2, 0, 1, 1);

        configureItemsTable();
        Button addButton = new Button("+ Добавить позицию");
        addButton.getStyleClass().add("primary-button");
        addButton.setOnAction(event -> addItem());
        editButton.getStyleClass().add("secondary-button");
        editButton.setOnAction(event -> editItem());
        removeButton.getStyleClass().add("ghost-button");
        removeButton.setOnAction(event -> removeItem());
        editButton.disableProperty().bind(itemsTable.getSelectionModel().selectedItemProperty().isNull());
        removeButton.disableProperty().bind(itemsTable.getSelectionModel().selectedItemProperty().isNull());

        totalLabel.getStyleClass().add("total-amount");
        HBox itemsHeader = new HBox(10, UiComponents.sectionTitle("Позиции заявки"),
                UiComponents.spacer(), new Label("Итого:"), totalLabel);
        itemsHeader.setAlignment(Pos.CENTER_LEFT);
        HBox itemButtons = new HBox(8, addButton, editButton, removeButton);

        VBox content = new VBox(16,
                headerGrid,
                UiComponents.field("Комментарий", commentArea),
                new Separator(),
                itemsHeader,
                itemButtons,
                itemsTable,
                UiComponents.hint(activeEmployees.isEmpty()
                        ? "Нет активных сотрудников. Закройте окно и добавьте сотрудника во вкладке «Сотрудники»."
                        : "В заявке должна быть хотя бы одна позиция. Названия позиций не должны повторяться."));
        content.setPadding(new Insets(4, 0, 0, 0));
        VBox.setVgrow(itemsTable, Priority.ALWAYS);
        getDialogPane().setContent(content);
        getDialogPane().setPrefSize(880, 720);

        items.addListener((ListChangeListener<SupplyItemInput>) change -> updateTotal());
        updateTotal();
        getDialogPane().lookupButton(getDialogPane().getButtonTypes().getFirst())
                .addEventFilter(ActionEvent.ACTION, event -> {
                    try {
                        save();
                    } catch (RuntimeException e) {
                        Alerts.error(getDialogPane().getScene().getWindow(),
                                "Не удалось создать заявку", e);
                        event.consume();
                    }
                });
    }

    private void configureItemsTable() {
        TableColumn<SupplyItemInput, String> nameColumn =
                UiComponents.textColumn("Наименование", 250, SupplyItemInput::name);
        TableColumn<SupplyItemInput, String> categoryColumn =
                UiComponents.textColumn("Категория", 150, SupplyItemInput::category);
        TableColumn<SupplyItemInput, Number> quantityColumn =
                UiComponents.numberColumn("Кол-во", 80, SupplyItemInput::quantity);
        TableColumn<SupplyItemInput, String> unitColumn =
                UiComponents.textColumn("Ед.", 70, SupplyItemInput::unit);
        TableColumn<SupplyItemInput, BigDecimal> priceColumn =
                UiComponents.moneyColumn("Цена", 110, SupplyItemInput::unitPrice);
        TableColumn<SupplyItemInput, BigDecimal> totalColumn =
                UiComponents.moneyColumn("Сумма", 120, item -> item.unitPrice()
                        .multiply(BigDecimal.valueOf(item.quantity()))
                        .setScale(2, RoundingMode.HALF_UP));

        itemsTable.getColumns().setAll(List.of(nameColumn, categoryColumn, quantityColumn,
                unitColumn, priceColumn, totalColumn));
        itemsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        itemsTable.setPlaceholder(UiComponents.hint("Позиции ещё не добавлены"));
        itemsTable.setRowFactory(view -> {
            TableRow<SupplyItemInput> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) {
                    itemsTable.getSelectionModel().select(row.getItem());
                    editItem();
                }
            });
            return row;
        });
    }

    private void addItem() {
        new ItemDialog(getDialogPane().getScene().getWindow(), null)
                .showAndWait()
                .ifPresent(items::add);
    }

    private void editItem() {
        SupplyItemInput current = itemsTable.getSelectionModel().getSelectedItem();
        if (current == null) {
            return;
        }
        int index = itemsTable.getSelectionModel().getSelectedIndex();
        new ItemDialog(getDialogPane().getScene().getWindow(), current)
                .showAndWait()
                .ifPresent(updated -> items.set(index, updated));
    }

    private void removeItem() {
        SupplyItemInput current = itemsTable.getSelectionModel().getSelectedItem();
        if (current != null) {
            items.remove(current);
        }
    }

    private void updateTotal() {
        BigDecimal total = items.stream()
                .map(item -> item.unitPrice().multiply(BigDecimal.valueOf(item.quantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        totalLabel.setText(Formats.money(total));
    }

    private void save() {
        Employee employee = employeeBox.getValue();
        if (employee == null) {
            throw new ValidationException("Выберите сотрудника.");
        }
        if (items.isEmpty()) {
            throw new ValidationException("Добавьте хотя бы одну позицию.");
        }
        if (datePicker.getValue() == null) {
            throw new ValidationException("Дата заявки обязательна.");
        }
        RequestInput input = new RequestInput(employee.id(), datePicker.getValue(),
                commentArea.getText(), List.copyOf(items));
        setResult(requestController.create(input));
    }
}
