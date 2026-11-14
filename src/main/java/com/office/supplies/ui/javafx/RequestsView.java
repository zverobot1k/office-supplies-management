package com.office.supplies.ui.javafx;

import com.office.supplies.controller.EmployeeController;
import com.office.supplies.controller.ExportController;
import com.office.supplies.controller.RequestController;
import com.office.supplies.exception.ValidationException;
import com.office.supplies.model.Employee;
import com.office.supplies.model.EmployeeFilter;
import com.office.supplies.model.RequestFilter;
import com.office.supplies.model.RequestSortField;
import com.office.supplies.model.RequestStatus;
import com.office.supplies.model.RequestSummary;
import com.office.supplies.model.SortDirection;
import com.office.supplies.model.SupplyItem;
import com.office.supplies.model.SupplyItemInput;
import com.office.supplies.model.SupplyRequest;
import com.office.supplies.ui.javafx.support.Alerts;
import com.office.supplies.ui.javafx.support.Formats;
import com.office.supplies.ui.javafx.support.UiComponents;
import com.office.supplies.ui.javafx.support.UiOption;
import com.office.supplies.util.InputParsers;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

/**
 * Вкладка заявок: фильтрация, таблица, детали заявки и операции над позициями.
 */
public final class RequestsView {

    private final EmployeeController employeeController;
    private final RequestController requestController;
    private final ExportController exportController;
    private final Consumer<String> statusSink;

    private final TextField queryField = new TextField();
    private final ComboBox<UiOption<RequestStatus>> statusFilter = new ComboBox<>();
    private final ComboBox<UiOption<Long>> employeeFilter = new ComboBox<>();
    private final DatePicker dateFrom = new DatePicker();
    private final DatePicker dateTo = new DatePicker();
    private final TextField minTotalField = new TextField();
    private final TextField maxTotalField = new TextField();
    private final ComboBox<UiOption<RequestSortField>> sortBox = new ComboBox<>();
    private final ComboBox<UiOption<SortDirection>> directionBox = new ComboBox<>();

    private final TableView<RequestSummary> table = new TableView<>();
    private final Label summaryLabel = new Label();

    private final VBox detailsPanel = new VBox(12);
    private final VBox emptyDetails = new VBox(8);
    private final ScrollPane detailsScroll;
    private final Label detailsTitle = new Label("Заявка");
    private final HBox statusHolder = new HBox();
    private final Label dateValue = new Label("—");
    private final Label employeeValue = new Label("—");
    private final Label departmentValue = new Label("—");
    private final Label createdValue = new Label("—");
    private final Label updatedValue = new Label("—");
    private final Label totalValue = new Label("—");
    private final Label commentValue = new Label("—");
    private final TableView<SupplyItem> itemsTable = new TableView<>();
    private final ComboBox<RequestStatus> targetStatusBox = new ComboBox<>();
    private final Label statusHint = new Label();
    private final Button editHeaderButton = new Button("Изменить дату / комментарий");
    private final Button addItemButton = new Button("+ Позиция");
    private final Button editItemButton = new Button("Изменить позицию");
    private final Button deleteItemButton = new Button("Удалить позицию");
    private final Button applyStatusButton = new Button("Применить статус");
    private final Button deleteRequestButton = new Button("Удалить заявку");

    private SupplyRequest selectedRequest;

    public RequestsView(EmployeeController employeeController,
                        RequestController requestController,
                        ExportController exportController,
                        Consumer<String> statusSink) {
        this.employeeController = employeeController;
        this.requestController = requestController;
        this.exportController = exportController;
        this.statusSink = statusSink;
        configureTable();
        configureItemsTable();
        configureDetails();
        this.detailsScroll = buildDetailsScroll();
    }

    public Node build() {
        configureFilters();

        Button searchButton = new Button("Найти");
        searchButton.getStyleClass().add("primary-button");
        searchButton.setOnAction(event -> search());
        Button resetButton = new Button("Сбросить");
        resetButton.getStyleClass().add("secondary-button");
        resetButton.setOnAction(event -> resetFilters());
        Button exportButton = new Button("Экспорт в Excel");
        exportButton.getStyleClass().add("secondary-button");
        exportButton.setOnAction(event -> exportCurrent());

        HBox firstRow = new HBox(14,
                UiComponents.field("Поиск", queryField),
                UiComponents.field("Статус", statusFilter),
                UiComponents.field("Сотрудник", employeeFilter),
                EmployeesView.alignBottom(searchButton),
                EmployeesView.alignBottom(resetButton),
                EmployeesView.alignBottom(exportButton));
        firstRow.setAlignment(Pos.BOTTOM_LEFT);
        firstRow.getStyleClass().add("filter-bar");
        HBox.setHgrow(queryField, Priority.ALWAYS);

        HBox secondRow = new HBox(14,
                UiComponents.field("Дата с", dateFrom),
                UiComponents.field("Дата по", dateTo),
                UiComponents.field("Сумма от, ₽", minTotalField),
                UiComponents.field("Сумма до, ₽", maxTotalField),
                UiComponents.field("Сортировка", sortBox),
                UiComponents.field("Направление", directionBox));
        secondRow.setAlignment(Pos.BOTTOM_LEFT);
        VBox filters = new VBox(10, firstRow, secondRow);
        filters.getStyleClass().add("filter-panel");

        Button createButton = new Button("+ Новая заявка");
        createButton.getStyleClass().add("primary-button");
        createButton.setOnAction(event -> createRequest());
        Button refreshButton = new Button("Обновить");
        refreshButton.getStyleClass().add("ghost-button");
        refreshButton.setOnAction(event -> refresh());
        HBox toolbar = new HBox(10, createButton, refreshButton,
                UiComponents.spacer(), summaryLabel);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        VBox left = new VBox(10, table, UiComponents.hint(
                "Выберите заявку, чтобы увидеть позиции и доступные действия."));
        VBox.setVgrow(table, Priority.ALWAYS);

        SplitPane split = new SplitPane(left, detailsScroll);
        split.setDividerPositions(0.62);
        split.getStyleClass().add("content-split");
        VBox.setVgrow(split, Priority.ALWAYS);

        VBox root = new VBox(14,
                UiComponents.sectionTitle("Заявки на офисные материалы"),
                filters,
                toolbar,
                split);
        root.getStyleClass().add("view-content");
        root.setPadding(new Insets(18));
        return root;
    }

    public void refreshAll() {
        reloadEmployees();
        refresh();
    }

    public void exportCurrentFilter() {
        exportCurrent();
    }

    public void refresh() {
        refreshAndSelect(currentSelectionId());
    }

    public void reloadEmployees() {
        Long selected = employeeFilter.getValue() == null ? null : employeeFilter.getValue().value();
        List<UiOption<Long>> options = new ArrayList<>();
        options.add(UiOption.all("Все сотрудники"));
        try {
            for (Employee employee : employeeController.findAll(EmployeeFilter.all())) {
                options.add(new UiOption<>(employee.fullName() + " — " + employee.department(),
                        employee.id()));
            }
            employeeFilter.getItems().setAll(options);
            UiOption<Long> match = options.stream()
                    .filter(option -> option.value() != null && option.value().equals(selected))
                    .findFirst()
                    .orElse(options.getFirst());
            employeeFilter.setValue(match);
        } catch (RuntimeException e) {
            Alerts.error(window(), "Не удалось загрузить список сотрудников", e);
        }
    }

    private void configureFilters() {
        queryField.setPromptText("Сотрудник, email, комментарий, позиция или категория");
        queryField.setOnAction(event -> search());

        List<UiOption<RequestStatus>> statuses = new ArrayList<>();
        statuses.add(UiOption.all("Все статусы"));
        Arrays.stream(RequestStatus.values())
                .map(status -> new UiOption<>(status.displayName(), status))
                .forEach(statuses::add);
        statusFilter.getItems().setAll(statuses);
        statusFilter.getSelectionModel().selectFirst();
        statusFilter.setPrefWidth(160);

        employeeFilter.setPrefWidth(240);
        employeeFilter.getItems().setAll(UiOption.<Long>all("Все сотрудники"));
        employeeFilter.getSelectionModel().selectFirst();

        dateFrom.setConverter(UiComponents.dateConverter());
        dateTo.setConverter(UiComponents.dateConverter());
        dateFrom.setPromptText("дд.мм.гггг");
        dateTo.setPromptText("дд.мм.гггг");
        dateFrom.setPrefWidth(140);
        dateTo.setPrefWidth(140);

        UnaryOperator<TextFormatter.Change> moneyFilter = change ->
                change.getControlNewText().matches("[\\d\\s.,]{0,16}") ? change : null;
        minTotalField.setTextFormatter(new TextFormatter<>(moneyFilter));
        maxTotalField.setTextFormatter(new TextFormatter<>(moneyFilter));
        minTotalField.setPromptText("0,00");
        maxTotalField.setPromptText("0,00");
        minTotalField.setPrefWidth(120);
        maxTotalField.setPrefWidth(120);

        sortBox.getItems().setAll(Arrays.stream(RequestSortField.values())
                .map(field -> new UiOption<>(field.displayName(), field))
                .toList());
        sortBox.getSelectionModel().select(findSort(RequestSortField.DATE));
        sortBox.setPrefWidth(180);

        directionBox.getItems().setAll(
                new UiOption<>("По убыванию", SortDirection.DESC),
                new UiOption<>("По возрастанию", SortDirection.ASC));
        directionBox.getSelectionModel().selectFirst();
        directionBox.setPrefWidth(160);
    }

    private static UiOption<RequestSortField> findSort(RequestSortField field) {
        return new UiOption<>(field.displayName(), field);
    }

    private void refreshAndSelect(Long requestId) {
        RequestFilter filter;
        try {
            filter = currentFilter();
        } catch (RuntimeException e) {
            Alerts.error(window(), "Проверьте параметры фильтра", e);
            return;
        }
        try {
            List<RequestSummary> requests = requestController.findAll(filter);
            table.getItems().setAll(requests);
            RequestSummary selection = null;
            if (requestId != null) {
                selection = requests.stream()
                        .filter(request -> request.id() == requestId)
                        .findFirst()
                        .orElse(null);
            }
            if (selection == null && !requests.isEmpty()) {
                selection = requests.getFirst();
            }
            if (selection != null) {
                table.getSelectionModel().select(selection);
                loadDetails(selection);
            } else {
                table.getSelectionModel().clearSelection();
                clearDetails();
            }
            BigDecimal total = requests.stream()
                    .map(RequestSummary::total)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            summaryLabel.setText("Найдено: " + requests.size()
                    + " · сумма: " + Formats.money(total));
            statusSink.accept("Заявки: " + requests.size() + " записей.");
        } catch (RuntimeException e) {
            Alerts.error(window(), "Не удалось загрузить заявки", e);
        }
    }

    private RequestFilter currentFilter() {
        BigDecimal min = InputParsers.parseOptionalDecimal(minTotalField.getText(), "Сумма от");
        BigDecimal max = InputParsers.parseOptionalDecimal(maxTotalField.getText(), "Сумма до");
        if (min != null && max != null && min.compareTo(max) > 0) {
            throw new ValidationException("Минимальная сумма не может быть больше максимальной.");
        }
        if (dateFrom.getValue() != null && dateTo.getValue() != null
                && dateFrom.getValue().isAfter(dateTo.getValue())) {
            throw new ValidationException("Дата начала не может быть позже даты окончания.");
        }
        UiOption<RequestStatus> status = statusFilter.getValue();
        UiOption<Long> employee = employeeFilter.getValue();
        UiOption<RequestSortField> sort = sortBox.getValue();
        UiOption<SortDirection> direction = directionBox.getValue();
        return new RequestFilter(
                queryField.getText(),
                status == null ? null : status.value(),
                employee == null ? null : employee.value(),
                dateFrom.getValue(),
                dateTo.getValue(),
                min,
                max,
                sort == null ? RequestSortField.DATE : sort.value(),
                direction == null ? SortDirection.DESC : direction.value());
    }

    private void search() {
        refreshAndSelect(null);
    }

    private void resetFilters() {
        queryField.clear();
        statusFilter.getSelectionModel().selectFirst();
        employeeFilter.getSelectionModel().selectFirst();
        dateFrom.setValue(null);
        dateTo.setValue(null);
        minTotalField.clear();
        maxTotalField.clear();
        sortBox.getSelectionModel().select(findSort(RequestSortField.DATE));
        directionBox.getSelectionModel().selectFirst();
        search();
    }

    private void createRequest() {
        if (employeeController.findActive().isEmpty()) {
            Alerts.warning(window(), "Нет активных сотрудников",
                    "Сначала добавьте или активируйте сотрудника во вкладке «Сотрудники».");
            return;
        }
        new RequestDialog(window(), employeeController, requestController)
                .showAndWait()
                .ifPresent(created -> {
                    refreshAndSelect(created.id());
                    statusSink.accept("Создана заявка №" + created.id()
                            + " на сумму " + Formats.money(created.total()) + ".");
                });
    }

    private void editHeader() {
        if (selectedRequest == null || !selectedRequest.status().isEditable()) {
            return;
        }
        long requestId = selectedRequest.id();
        new RequestHeaderDialog(window(), selectedRequest,
                (date, comment) -> requestController.updateHeader(requestId, date, comment))
                .showAndWait()
                .ifPresent(saved -> {
                    refreshAndSelect(requestId);
                    statusSink.accept("Заявка №" + requestId + " обновлена.");
                });
    }

    private void addItem() {
        if (selectedRequest == null) {
            return;
        }
        long requestId = selectedRequest.id();
        new ItemDialog(window(), null)
                .showAndWait()
                .ifPresent(item -> mutate("Не удалось добавить позицию",
                        () -> requestController.addItem(requestId, item), requestId));
    }

    private void editItem() {
        if (selectedRequest == null) {
            return;
        }
        SupplyItem current = itemsTable.getSelectionModel().getSelectedItem();
        if (current == null) {
            return;
        }
        SupplyItemInput input = new SupplyItemInput(current.name(), current.category(),
                current.quantity(), current.unit(), current.unitPrice());
        long requestId = selectedRequest.id();
        new ItemDialog(window(), input)
                .showAndWait()
                .ifPresent(updated -> mutate("Не удалось изменить позицию",
                        () -> requestController.updateItem(requestId, current.id(), updated),
                        requestId));
    }

    private void deleteItem() {
        if (selectedRequest == null) {
            return;
        }
        SupplyItem item = itemsTable.getSelectionModel().getSelectedItem();
        if (item == null) {
            return;
        }
        if (!Alerts.confirm(window(), "Удалить позицию?",
                "Позиция «" + item.name() + "» будет удалена из заявки.", "Удалить")) {
            return;
        }
        long requestId = selectedRequest.id();
        mutate("Не удалось удалить позицию",
                () -> requestController.deleteItem(requestId, item.id()), requestId);
    }

    private void applyStatus() {
        if (selectedRequest == null) {
            return;
        }
        RequestStatus target = targetStatusBox.getValue();
        if (target == null) {
            return;
        }
        long requestId = selectedRequest.id();
        if (!Alerts.confirm(window(), "Изменить статус заявки?",
                "Заявка №" + requestId + ": «" + selectedRequest.status().displayName()
                        + "» → «" + target.displayName() + "».", "Изменить статус")) {
            return;
        }
        try {
            requestController.changeStatus(requestId, target);
            refreshAndSelect(requestId);
            statusSink.accept("Статус заявки №" + requestId + " изменён на «"
                    + target.displayName() + "».");
        } catch (RuntimeException e) {
            Alerts.error(window(), "Не удалось изменить статус заявки", e);
        }
    }

    private void deleteRequest() {
        if (selectedRequest == null) {
            return;
        }
        long requestId = selectedRequest.id();
        if (!Alerts.confirm(window(), "Удалить заявку?",
                "Заявка №" + requestId + " будет удалена вместе со всеми позициями. "
                        + "Действие необратимо.", "Удалить")) {
            return;
        }
        try {
            requestController.delete(requestId);
            refreshAndSelect(null);
            statusSink.accept("Заявка №" + requestId + " удалена.");
        } catch (RuntimeException e) {
            Alerts.error(window(), "Не удалось удалить заявку", e);
        }
    }

    private void mutate(String errorHeader, Runnable action, long requestId) {
        try {
            action.run();
            refreshAndSelect(requestId);
            statusSink.accept("Заявка №" + requestId + " обновлена.");
        } catch (RuntimeException e) {
            Alerts.error(window(), errorHeader, e);
        }
    }

    private void exportCurrent() {
        RequestFilter filter;
        try {
            filter = currentFilter();
        } catch (RuntimeException e) {
            Alerts.error(window(), "Проверьте параметры экспорта", e);
            return;
        }
        try {
            Path file = exportController.exportRequests(filter);
            Path absolute = file.toAbsolutePath();
            Alerts.infoWithFolder(window(), "Excel-экспорт завершён",
                    "Файл сохранён:\n" + absolute, absolute.getParent());
            statusSink.accept("Excel-файл сохранён: " + absolute);
        } catch (RuntimeException e) {
            Alerts.error(window(), "Не удалось экспортировать заявки", e);
        }
    }

    private void configureTable() {
        TableColumn<RequestSummary, Number> idColumn =
                UiComponents.numberColumn("№", 60, RequestSummary::id);
        TableColumn<RequestSummary, LocalDate> dateColumn =
                UiComponents.dateColumn("Дата", 100, RequestSummary::requestDate);
        TableColumn<RequestSummary, String> employeeColumn =
                UiComponents.textColumn("Сотрудник", 210, RequestSummary::employeeName);
        TableColumn<RequestSummary, String> departmentColumn =
                UiComponents.textColumn("Отдел", 145, RequestSummary::employeeDepartment);
        TableColumn<RequestSummary, RequestStatus> statusColumn =
                UiComponents.statusColumn("Статус", 120, RequestSummary::status);
        TableColumn<RequestSummary, Number> itemCountColumn =
                UiComponents.numberColumn("Поз.", 65, RequestSummary::itemCount);
        TableColumn<RequestSummary, BigDecimal> totalColumn =
                UiComponents.moneyColumn("Сумма", 125, RequestSummary::total);
        TableColumn<RequestSummary, String> commentColumn =
                UiComponents.textColumn("Комментарий", 170,
                        request -> Formats.textOrDash(request.comment()));

        table.getColumns().setAll(List.of(idColumn, dateColumn, employeeColumn,
                departmentColumn, statusColumn, itemCountColumn, totalColumn, commentColumn));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setItems(FXCollections.observableArrayList());
        table.setPlaceholder(UiComponents.hint("Заявки не найдены"));
        table.getSelectionModel().selectedItemProperty().addListener(
                (observable, oldValue, newValue) -> loadDetails(newValue));
    }

    private void configureItemsTable() {
        TableColumn<SupplyItem, String> nameColumn =
                UiComponents.textColumn("Наименование", 220, SupplyItem::name);
        TableColumn<SupplyItem, String> categoryColumn =
                UiComponents.textColumn("Категория", 130, SupplyItem::category);
        TableColumn<SupplyItem, Number> quantityColumn =
                UiComponents.numberColumn("Кол-во", 65, SupplyItem::quantity);
        TableColumn<SupplyItem, String> unitColumn =
                UiComponents.textColumn("Ед.", 65, SupplyItem::unit);
        TableColumn<SupplyItem, BigDecimal> priceColumn =
                UiComponents.moneyColumn("Цена", 105, SupplyItem::unitPrice);
        TableColumn<SupplyItem, BigDecimal> totalColumn =
                UiComponents.moneyColumn("Сумма", 115, SupplyItem::lineTotal);

        itemsTable.getColumns().setAll(List.of(nameColumn, categoryColumn, quantityColumn,
                unitColumn, priceColumn, totalColumn));
        itemsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        itemsTable.setItems(FXCollections.observableArrayList());
        itemsTable.setPlaceholder(UiComponents.hint("Позиции отсутствуют"));
        itemsTable.getSelectionModel().selectedItemProperty().addListener(
                (observable, oldValue, newValue) -> updateItemButtons());
    }

    private void configureDetails() {
        detailsTitle.getStyleClass().add("details-title");
        statusHolder.setAlignment(Pos.CENTER_LEFT);
        HBox titleRow = new HBox(12, detailsTitle, statusHolder);
        titleRow.setAlignment(Pos.CENTER_LEFT);

        GridPane meta = new GridPane();
        meta.setHgap(24);
        meta.setVgap(10);
        addMeta(meta, 0, 0, "Дата", dateValue);
        addMeta(meta, 1, 0, "Сотрудник", employeeValue);
        addMeta(meta, 2, 0, "Отдел", departmentValue);
        addMeta(meta, 0, 1, "Создана", createdValue);
        addMeta(meta, 1, 1, "Изменена", updatedValue);
        addMeta(meta, 2, 1, "Итого", totalValue);
        addMeta(meta, 0, 2, "Комментарий", commentValue);
        GridPane.setColumnSpan(commentValue.getParent(), 3);
        for (Label value : List.of(employeeValue, departmentValue, commentValue)) {
            value.setWrapText(true);
            value.setMaxWidth(520);
        }
        totalValue.getStyleClass().add("total-amount");

        addItemButton.getStyleClass().add("primary-button");
        addItemButton.setOnAction(event -> addItem());
        editItemButton.getStyleClass().add("secondary-button");
        editItemButton.setOnAction(event -> editItem());
        deleteItemButton.getStyleClass().add("danger-button");
        deleteItemButton.setOnAction(event -> deleteItem());
        HBox itemButtons = new HBox(8, addItemButton, editItemButton, deleteItemButton);
        itemButtons.setAlignment(Pos.CENTER_LEFT);

        targetStatusBox.setPromptText("Выберите новый статус");
        targetStatusBox.setPrefWidth(190);
        targetStatusBox.valueProperty().addListener((observable, oldValue, newValue) ->
                applyStatusButton.setDisable(newValue == null));
        applyStatusButton.getStyleClass().add("secondary-button");
        applyStatusButton.setDisable(true);
        applyStatusButton.setOnAction(event -> applyStatus());
        statusHint.getStyleClass().add("hint");
        HBox statusRow = new HBox(10, new Label("Новый статус:"), targetStatusBox,
                applyStatusButton, statusHint);
        statusRow.setAlignment(Pos.CENTER_LEFT);

        editHeaderButton.getStyleClass().add("secondary-button");
        editHeaderButton.setOnAction(event -> editHeader());
        deleteRequestButton.getStyleClass().add("danger-button");
        deleteRequestButton.setOnAction(event -> deleteRequest());
        HBox requestActions = new HBox(8, editHeaderButton, deleteRequestButton);
        requestActions.setAlignment(Pos.CENTER_LEFT);

        detailsPanel.setPadding(new Insets(16));
        detailsPanel.getStyleClass().add("details-panel");
        detailsPanel.getChildren().setAll(
                titleRow,
                meta,
                new Separator(),
                UiComponents.sectionTitle("Позиции заявки"),
                itemsTable,
                itemButtons,
                new Separator(),
                statusRow,
                requestActions);
        VBox.setVgrow(itemsTable, Priority.ALWAYS);

        emptyDetails.setAlignment(Pos.CENTER);
        emptyDetails.getChildren().setAll(
                UiComponents.sectionTitle("Заявка не выбрана"),
                UiComponents.hint("Выберите заявку в таблице слева, чтобы открыть детали."));
        emptyDetails.setPadding(new Insets(40));
        detailsPanel.setVisible(false);
        detailsPanel.setManaged(false);
    }

    private ScrollPane buildDetailsScroll() {
        ScrollPane scroll = new ScrollPane(new StackPane(emptyDetails, detailsPanel));
        scroll.setFitToWidth(true);
        scroll.setFitToHeight(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("details-scroll");
        return scroll;
    }

    private static void addMeta(GridPane grid, int column, int row,
                                String caption, Label value) {
        Label captionLabel = new Label(caption);
        captionLabel.getStyleClass().add("meta-label");
        value.getStyleClass().add("meta-value");
        VBox box = new VBox(3, captionLabel, value);
        GridPane.setHgrow(box, Priority.ALWAYS);
        grid.add(box, column, row);
    }

    private void loadDetails(RequestSummary summary) {
        if (summary == null) {
            clearDetails();
            return;
        }
        try {
            SupplyRequest request = requestController.get(summary.id());
            selectedRequest = request;
            renderDetails(request);
        } catch (RuntimeException e) {
            clearDetails();
            Alerts.error(window(), "Не удалось загрузить заявку №" + summary.id(), e);
        }
    }

    private void renderDetails(SupplyRequest request) {
        detailsTitle.setText("Заявка №" + request.id());
        statusHolder.getChildren().setAll(UiComponents.statusBadge(request.status()));
        dateValue.setText(Formats.date(request.requestDate()));
        employeeValue.setText(request.employeeName());
        departmentValue.setText(request.employeeDepartment());
        createdValue.setText(Formats.dateTime(request.createdAt()));
        updatedValue.setText(Formats.dateTime(request.updatedAt()));
        totalValue.setText(Formats.money(request.total()));
        commentValue.setText(Formats.textOrDash(request.comment()));
        itemsTable.getItems().setAll(request.items());

        List<RequestStatus> transitions = new ArrayList<>(request.status().allowedTransitions());
        targetStatusBox.getItems().setAll(transitions);
        targetStatusBox.getSelectionModel().clearSelection();
        statusHint.setText(transitions.isEmpty()
                ? "Конечный статус, переходы недоступны"
                : "Доступно: " + request.status().allowedTransitionsText());

        boolean editable = request.status().isEditable();
        editHeaderButton.setDisable(!editable);
        addItemButton.setDisable(!editable);
        updateItemButtons();
        applyStatusButton.setDisable(targetStatusBox.getValue() == null);
        deleteRequestButton.setDisable(!canDelete(request.status()));
        Tooltip.install(deleteRequestButton, new Tooltip(canDelete(request.status())
                ? "Удалить заявку и все её позиции"
                : "Удалить можно только новую, отклонённую или отменённую заявку"));

        detailsPanel.setVisible(true);
        detailsPanel.setManaged(true);
        emptyDetails.setVisible(false);
        emptyDetails.setManaged(false);
    }

    private void updateItemButtons() {
        boolean editable = selectedRequest != null && selectedRequest.status().isEditable();
        boolean hasItem = itemsTable.getSelectionModel().getSelectedItem() != null;
        editItemButton.setDisable(!editable || !hasItem);
        deleteItemButton.setDisable(!editable || !hasItem);
        addItemButton.setDisable(!editable);
    }

    private void clearDetails() {
        selectedRequest = null;
        itemsTable.getItems().clear();
        targetStatusBox.getItems().clear();
        detailsPanel.setVisible(false);
        detailsPanel.setManaged(false);
        emptyDetails.setVisible(true);
        emptyDetails.setManaged(true);
        editHeaderButton.setDisable(true);
        addItemButton.setDisable(true);
        editItemButton.setDisable(true);
        deleteItemButton.setDisable(true);
        applyStatusButton.setDisable(true);
        deleteRequestButton.setDisable(true);
    }

    private Long currentSelectionId() {
        if (selectedRequest != null) {
            return selectedRequest.id();
        }
        RequestSummary selected = table.getSelectionModel().getSelectedItem();
        return selected == null ? null : selected.id();
    }

    private static boolean canDelete(RequestStatus status) {
        return status == RequestStatus.NEW
                || status == RequestStatus.REJECTED
                || status == RequestStatus.CANCELLED;
    }

    private Window window() {
        return table.getScene() == null ? null : table.getScene().getWindow();
    }
}
