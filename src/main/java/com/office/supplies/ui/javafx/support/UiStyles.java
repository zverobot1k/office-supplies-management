package com.office.supplies.ui.javafx.support;

import javafx.scene.control.DialogPane;

import java.net.URL;
import java.util.Objects;

/**
 * Подключение общего CSS к окнам и диалогам JavaFX.
 */
public final class UiStyles {

    private static final String STYLESHEET = loadStylesheet();

    private UiStyles() {
    }

    public static String stylesheet() {
        return STYLESHEET;
    }

    public static void apply(DialogPane pane) {
        if (!pane.getStylesheets().contains(STYLESHEET)) {
            pane.getStylesheets().add(STYLESHEET);
        }
    }

    private static String loadStylesheet() {
        URL resource = UiStyles.class.getResource("/ui/app.css");
        return Objects.requireNonNull(resource, "Не найден ресурс /ui/app.css").toExternalForm();
    }
}
