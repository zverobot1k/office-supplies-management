package com.office.supplies.ui.javafx.support;

import com.office.supplies.exception.AppException;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DialogPane;
import javafx.scene.layout.Region;
import javafx.stage.Window;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.Desktop;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Optional;

/**
 * Диалоги уведомлений, подтверждений и ошибок.
 */
public final class Alerts {

    private static final Logger LOGGER = LoggerFactory.getLogger(Alerts.class);

    private Alerts() {
    }

    public static void info(Window owner, String header, String message) {
        show(owner, Alert.AlertType.INFORMATION, "Информация", header, message);
    }

    public static void warning(Window owner, String header, String message) {
        show(owner, Alert.AlertType.WARNING, "Предупреждение", header, message);
    }

    public static void error(Window owner, String header, Throwable error) {
        String message;
        if (error instanceof AppException appException) {
            message = appException.getMessage();
        } else {
            LOGGER.error("Непредвиденная ошибка в JavaFX-интерфейсе", error);
            message = "Непредвиденная ошибка: " + (error.getMessage() == null
                    ? error.getClass().getSimpleName() : error.getMessage());
        }
        show(owner, Alert.AlertType.ERROR, "Ошибка", header, message);
    }

    public static boolean confirm(Window owner, String header, String message, String confirmLabel) {
        ButtonType confirm = new ButtonType(confirmLabel, ButtonBar.ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType("Отмена", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert alert = create(owner, Alert.AlertType.CONFIRMATION, "Подтверждение", header, message);
        alert.getButtonTypes().setAll(confirm, cancel);
        alert.getDialogPane().lookupButton(confirm).getStyleClass().add("danger-button");
        Optional<ButtonType> result = alert.showAndWait();
        return result.isPresent() && result.get() == confirm;
    }

    public static void infoWithFolder(Window owner, String header, String message, Path folder) {
        ButtonType open = new ButtonType("Открыть папку", ButtonBar.ButtonData.OK_DONE);
        ButtonType close = new ButtonType("Закрыть", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert alert = create(owner, Alert.AlertType.INFORMATION, "Информация", header, message);
        alert.getButtonTypes().setAll(open, close);
        Optional<ButtonType> result = alert.showAndWait();
        if (result.isPresent() && result.get() == open) {
            openFolder(owner, folder);
        }
    }

    private static void openFolder(Window owner, Path folder) {
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(folder.toFile());
                return;
            }
            warning(owner, "Не удалось открыть папку",
                    "Операционная система не поддерживает открытие файлового менеджера. Путь: " + folder);
        } catch (IOException | UnsupportedOperationException e) {
            warning(owner, "Не удалось открыть папку", "Путь: " + folder + "\n" + e.getMessage());
        }
    }

    private static void show(Window owner, Alert.AlertType type, String title,
                             String header, String message) {
        Alert alert = create(owner, type, title, header, message);
        alert.showAndWait();
    }

    private static Alert create(Window owner, Alert.AlertType type, String title,
                                String header, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(header);
        alert.setContentText(message);
        if (owner != null) {
            alert.initOwner(owner);
        }
        DialogPane pane = alert.getDialogPane();
        pane.setMinHeight(Region.USE_PREF_SIZE);
        UiStyles.apply(pane);
        return alert;
    }
}
