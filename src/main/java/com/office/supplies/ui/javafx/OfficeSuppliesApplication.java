package com.office.supplies.ui.javafx;

import com.office.supplies.AppContext;
import javafx.application.Application;
import javafx.stage.Stage;

import java.util.Objects;

/**
 * Запуск JavaFX-приложения с уже созданным контекстом приложения.
 * Контекст создаётся в {@code Main}, чтобы ошибки конфигурации и БД
 * обрабатывались одинаково для консольного и графического режимов.
 */
public final class OfficeSuppliesApplication extends Application {

    private static AppContext pendingContext;
    private AppContext context;

    public static void launchWith(AppContext appContext) {
        if (pendingContext != null) {
            throw new IllegalStateException("JavaFX-приложение уже запущено.");
        }
        pendingContext = Objects.requireNonNull(appContext, "appContext");
        Application.launch(OfficeSuppliesApplication.class);
    }

    @Override
    public void init() {
        context = Objects.requireNonNull(pendingContext,
                "Контекст приложения не передан в JavaFX.");
        pendingContext = null;
    }

    @Override
    public void start(Stage stage) {
        new MainView(context).show(stage);
    }

    @Override
    public void stop() {
        if (context != null) {
            context.close();
        }
    }
}
