package com.office.supplies.ui.javafx;

import com.office.supplies.AppContext;
import com.office.supplies.ui.javafx.support.Alerts;
import com.office.supplies.ui.javafx.support.UiStyles;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * Главное окно JavaFX-приложения: меню, вкладки и строка состояния.
 * UI не содержит SQL и бизнес-правил — все действия идут через контроллеры.
 */
public final class MainView {

    private final AppContext context;
    private final RequestsView requestsView;
    private final EmployeesView employeesView;
    private final StatisticsView statisticsView;
    private final Label statusLabel = new Label("Готово");
    private Stage stage;

    public MainView(AppContext context) {
        this.context = context;
        this.requestsView = new RequestsView(context.employees(), context.requests(),
                context.export(), this::setStatus);
        this.employeesView = new EmployeesView(context.employees(), this::setStatus,
                () -> requestsView.refreshAll());
        this.statisticsView = new StatisticsView(context.statistics(), this::setStatus);
    }

    public void show(Stage stage) {
        this.stage = stage;
        BorderPane root = new BorderPane();
        root.getStyleClass().add("app-root");

        VBox top = new VBox(createMenuBar(), createHeader());
        root.setTop(top);
        root.setCenter(createTabs());
        root.setBottom(createStatusBar());

        Scene scene = new Scene(root, 1420, 900);
        scene.getStylesheets().add(UiStyles.stylesheet());
        stage.setTitle("Office Supplies Management — КР №2 (JavaFX)");
        stage.setScene(scene);
        stage.setMinWidth(1180);
        stage.setMinHeight(720);
        stage.show();
        stage.centerOnScreen();

        refreshAll();
        setStatus("Подключено к PostgreSQL. Выберите раздел для работы.");
    }

    private MenuBar createMenuBar() {
        Menu file = new Menu("Файл");
        MenuItem export = new MenuItem("Экспорт заявок в Excel…");
        export.setAccelerator(new KeyCodeCombination(KeyCode.E, KeyCombination.SHORTCUT_DOWN));
        export.setOnAction(event -> requestsView.exportCurrentFilter());
        MenuItem exit = new MenuItem("Выход");
        exit.setAccelerator(new KeyCodeCombination(KeyCode.Q, KeyCombination.SHORTCUT_DOWN));
        exit.setOnAction(event -> Platform.exit());
        file.getItems().addAll(export, new SeparatorMenuItem(), exit);

        Menu service = new Menu("Сервис");
        MenuItem refresh = new MenuItem("Обновить данные");
        refresh.setAccelerator(new KeyCodeCombination(KeyCode.R, KeyCombination.SHORTCUT_DOWN));
        refresh.setOnAction(event -> refreshAll());
        MenuItem seed = new MenuItem("Добавить демонстрационные данные…");
        seed.setOnAction(event -> seedDemoData());
        service.getItems().addAll(refresh, seed);

        Menu help = new Menu("Справка");
        MenuItem about = new MenuItem("О программе");
        about.setOnAction(event -> showAbout());
        help.getItems().add(about);

        return new MenuBar(file, service, help);
    }

    private HBox createHeader() {
        Label logo = new Label("OS");
        logo.getStyleClass().add("logo");
        Label title = new Label("Office Supplies Management");
        title.getStyleClass().add("app-title");
        Label subtitle = new Label("Заявки на офисные материалы · КР №2 · JavaFX");
        subtitle.getStyleClass().add("app-subtitle");
        VBox titles = new VBox(3, title, subtitle);
        Label badge = new Label("JavaFX 21 · PostgreSQL 16");
        badge.getStyleClass().add("header-badge");
        HBox header = new HBox(14, logo, titles, new Region(), badge);
        HBox.setHgrow(header.getChildren().get(2), Priority.ALWAYS);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(14, 22, 16, 22));
        header.getStyleClass().add("app-header");
        return header;
    }

    private TabPane createTabs() {
        Tab requests = new Tab("Заявки", requestsView.build());
        Tab employees = new Tab("Сотрудники", employeesView.build());
        Tab statistics = new Tab("Статистика", statisticsView.build());
        requests.setClosable(false);
        employees.setClosable(false);
        statistics.setClosable(false);
        TabPane tabs = new TabPane(requests, employees, statistics);
        tabs.getStyleClass().add("main-tabs");
        tabs.getSelectionModel().selectedItemProperty().addListener((observable, oldTab, newTab) -> {
            if (newTab == employees) {
                employeesView.refresh();
            } else if (newTab == statistics) {
                statisticsView.refresh();
            } else if (newTab == requests) {
                requestsView.refresh();
            }
        });
        return tabs;
    }

    private HBox createStatusBar() {
        statusLabel.getStyleClass().add("status-text");
        Label mode = new Label("UI → Controller → Service → Repository → PostgreSQL");
        mode.getStyleClass().add("status-mode");
        HBox bar = new HBox(12, statusLabel, new Region(), mode);
        HBox.setHgrow(bar.getChildren().get(1), Priority.ALWAYS);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(8, 18, 8, 18));
        bar.getStyleClass().add("status-bar");
        return bar;
    }

    private void refreshAll() {
        requestsView.refreshAll();
        employeesView.refresh();
        statisticsView.refresh();
        setStatus("Данные обновлены.");
    }

    private void seedDemoData() {
        if (!Alerts.confirm(stage, "Добавить демонстрационные данные?",
                "Данные добавляются только в пустую базу: 11 сотрудников, 14 заявок и 38 позиций.",
                "Добавить")) {
            return;
        }
        try {
            var result = context.seed().seed();
            refreshAll();
            Alerts.info(stage, "Демо-данные добавлены",
                    "Сотрудников: " + result.employees()
                            + "\nЗаявок: " + result.requests()
                            + "\nПозиций: " + result.items());
            setStatus("Демонстрационные данные добавлены.");
        } catch (RuntimeException e) {
            Alerts.error(stage, "Не удалось добавить демо-данные", e);
        }
    }

    private void showAbout() {
        Alerts.info(stage, "Office Supplies Management — КР №2",
                """
                        Система управления заявками на офисные материалы.
                        Интерфейс: JavaFX 21 (таблицы, формы, фильтры, график, Excel-экспорт).
                        Хранилище: PostgreSQL 16 через JDBC и HikariCP.
                        Архитектура: UI → Controller → Service → Repository → Database.
                        """);
    }

    private void setStatus(String text) {
        statusLabel.setText(text);
    }
}
