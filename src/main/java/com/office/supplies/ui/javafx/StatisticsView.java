package com.office.supplies.ui.javafx;

import com.office.supplies.controller.StatisticsController;
import com.office.supplies.model.stats.CategoryStat;
import com.office.supplies.model.stats.EmployeeStat;
import com.office.supplies.model.stats.MonthlyStat;
import com.office.supplies.model.stats.OverallStats;
import com.office.supplies.model.stats.StatusStat;
import com.office.supplies.ui.javafx.support.Alerts;
import com.office.supplies.ui.javafx.support.Formats;
import com.office.supplies.ui.javafx.support.UiComponents;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Spinner;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Вкладка статистики: сводные карточки, график по месяцам и таблицы.
 */
public final class StatisticsView {

    private final StatisticsController statisticsController;
    private final Consumer<String> statusSink;

    private final StatCard employeesCard = new StatCard("Сотрудники");
    private final StatCard requestsCard = new StatCard("Заявки");
    private final StatCard itemsCard = new StatCard("Позиции");
    private final StatCard totalCard = new StatCard("Общая стоимость");
    private final StatCard averageCard = new StatCard("Средняя заявка");

    private final TableView<StatusStat> statusTable = new TableView<>();
    private final TableView<CategoryStat> categoriesTable = new TableView<>();
    private final TableView<EmployeeStat> employeesTable = new TableView<>();
    private final BarChart<String, Number> monthlyChart;
    private final Spinner<Integer> monthsSpinner = new Spinner<>(1, 60, 12);
    private final Label updatedLabel = new Label();

    public StatisticsView(StatisticsController statisticsController, Consumer<String> statusSink) {
        this.statisticsController = statisticsController;
        this.statusSink = statusSink;
        CategoryAxis monthAxis = new CategoryAxis();
        NumberAxis amountAxis = new NumberAxis();
        amountAxis.setLabel("Сумма, ₽");
        monthlyChart = new BarChart<>(monthAxis, amountAxis);
        monthlyChart.setLegendVisible(false);
        monthlyChart.setAnimated(false);
        monthlyChart.setCategoryGap(10);
        monthlyChart.setPrefHeight(300);
        configureTables();
    }

    public Node build() {
        HBox cards = new HBox(14, employeesCard, requestsCard, itemsCard, totalCard, averageCard);
        cards.setAlignment(Pos.CENTER_LEFT);
        for (Node card : cards.getChildren()) {
            HBox.setHgrow(card, Priority.ALWAYS);
        }

        monthsSpinner.setEditable(false);
        monthsSpinner.setPrefWidth(90);
        Button refreshButton = new Button("Обновить");
        refreshButton.getStyleClass().add("primary-button");
        refreshButton.setOnAction(event -> refresh());
        HBox toolbar = new HBox(10,
                UiComponents.sectionTitle("Статистика"),
                UiComponents.spacer(),
                new Label("Период:"),
                monthsSpinner,
                new Label("мес."),
                refreshButton,
                updatedLabel);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        VBox chartBox = titledBox("Сумма заявок по месяцам", monthlyChart);
        VBox statusBox = titledBox("Распределение по статусам", statusTable);
        HBox charts = new HBox(14, chartBox, statusBox);
        HBox.setHgrow(chartBox, Priority.ALWAYS);
        HBox.setHgrow(statusBox, Priority.ALWAYS);
        chartBox.setPrefWidth(760);
        statusBox.setPrefWidth(420);

        VBox categoriesBox = titledBox("Топ категорий", categoriesTable);
        VBox employeesBox = titledBox("Топ сотрудников", employeesTable);
        HBox bottom = new HBox(14, categoriesBox, employeesBox);
        HBox.setHgrow(categoriesBox, Priority.ALWAYS);
        HBox.setHgrow(employeesBox, Priority.ALWAYS);

        VBox content = new VBox(16, toolbar, cards, charts, bottom);
        content.setPadding(new Insets(18));

        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("statistics-scroll");
        return scroll;
    }

    public void refresh() {
        int months = monthsSpinner.getValue() == null ? 12 : monthsSpinner.getValue();
        try {
            OverallStats overall = statisticsController.overall();
            employeesCard.setValue(Formats.number(overall.employeeCount()),
                    "активных: " + Formats.number(overall.activeEmployeeCount()));
            requestsCard.setValue(Formats.number(overall.requestCount()), "за всё время");
            itemsCard.setValue(Formats.number(overall.itemCount()), "строк в заявках");
            totalCard.setValue(Formats.money(overall.totalAmount()), "по всем статусам");
            averageCard.setValue(Formats.money(overall.averageRequestAmount()), "на одну заявку");

            List<StatusStat> statuses = statisticsController.byStatus();
            statusTable.getItems().setAll(statuses);
            statusTable.setPlaceholder(UiComponents.hint("Нет данных"));

            categoriesTable.getItems().setAll(statisticsController.topCategories(10));
            categoriesTable.setPlaceholder(UiComponents.hint("Нет данных"));

            employeesTable.getItems().setAll(statisticsController.topEmployees(10));
            employeesTable.setPlaceholder(UiComponents.hint("Нет данных"));

            renderMonthly(statisticsController.monthly(months));
            updatedLabel.setText("Обновлено: " + LocalTime.now()
                    .format(DateTimeFormatter.ofPattern("HH:mm:ss")));
            statusSink.accept("Статистика обновлена.");
        } catch (RuntimeException e) {
            Alerts.error(window(), "Не удалось загрузить статистику", e);
        }
    }

    private void renderMonthly(List<MonthlyStat> monthly) {
        Map<String, MonthlyStat> byLabel = new HashMap<>();
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName("Сумма заявок");
        for (MonthlyStat stat : monthly) {
            String label = Formats.month(stat.month());
            byLabel.put(label, stat);
            XYChart.Data<String, Number> data =
                    new XYChart.Data<>(label, stat.totalAmount().doubleValue());
            data.nodeProperty().addListener((observable, oldNode, newNode) -> {
                if (newNode != null) {
                    MonthlyStat source = byLabel.get(data.getXValue());
                    Tooltip.install(newNode, new Tooltip(source == null ? ""
                            : source.requestCount() + " заявок · "
                            + Formats.money(source.totalAmount())));
                }
            });
            series.getData().add(data);
        }
        monthlyChart.getData().setAll(series);
    }

    private void configureTables() {
        statusTable.getColumns().setAll(List.of(
                UiComponents.statusColumn("Статус", 150, StatusStat::status),
                UiComponents.numberColumn("Заявок", 100, StatusStat::requestCount),
                UiComponents.moneyColumn("Сумма", 150, StatusStat::totalAmount)));
        statusTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        statusTable.setItems(FXCollections.observableArrayList());
        statusTable.setPrefHeight(300);

        categoriesTable.getColumns().setAll(List.of(
                UiComponents.textColumn("Категория", 220, CategoryStat::category),
                UiComponents.numberColumn("Позиций", 90, CategoryStat::itemLineCount),
                UiComponents.numberColumn("Кол-во", 90, CategoryStat::totalQuantity),
                UiComponents.moneyColumn("Сумма", 140, CategoryStat::totalAmount)));
        categoriesTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        categoriesTable.setItems(FXCollections.observableArrayList());
        categoriesTable.setPrefHeight(300);

        employeesTable.getColumns().setAll(List.of(
                UiComponents.numberColumn("ID", 60, EmployeeStat::employeeId),
                UiComponents.textColumn("Сотрудник", 230, EmployeeStat::employeeName),
                UiComponents.textColumn("Отдел", 160, EmployeeStat::department),
                UiComponents.numberColumn("Заявок", 90, EmployeeStat::requestCount),
                UiComponents.moneyColumn("Сумма", 140, EmployeeStat::totalAmount)));
        employeesTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        employeesTable.setItems(FXCollections.observableArrayList());
        employeesTable.setPrefHeight(300);
    }

    private static VBox titledBox(String title, Node content) {
        VBox box = new VBox(10, UiComponents.sectionTitle(title), content);
        box.getStyleClass().add("chart-card");
        box.setPadding(new Insets(14));
        VBox.setVgrow(content, Priority.ALWAYS);
        return box;
    }

    private Window window() {
        return monthlyChart.getScene() == null ? null : monthlyChart.getScene().getWindow();
    }

    /**
     * Компактная карточка сводного показателя.
     */
    private static final class StatCard extends VBox {

        private final Label value = new Label("—");
        private final Label caption = new Label();

        private StatCard(String title) {
            super(5);
            Label titleLabel = new Label(title);
            titleLabel.getStyleClass().add("stat-title");
            value.getStyleClass().add("stat-value");
            caption.getStyleClass().add("stat-sub");
            getChildren().setAll(titleLabel, value, caption);
            getStyleClass().add("stat-card");
            setPadding(new Insets(14, 16, 14, 16));
            setMinWidth(170);
        }

        private void setValue(String formattedValue, String note) {
            value.setText(formattedValue);
            caption.setText(note);
        }
    }
}
