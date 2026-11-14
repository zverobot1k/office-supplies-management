package com.office.supplies.ui.javafx;

import com.office.supplies.exception.ValidationException;
import com.office.supplies.model.SupplyRequest;
import com.office.supplies.ui.javafx.support.Alerts;
import com.office.supplies.ui.javafx.support.UiComponents;
import com.office.supplies.ui.javafx.support.UiStyles;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.TextArea;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.time.LocalDate;
import java.util.function.BiConsumer;

/**
 * Диалог изменения даты и комментария заявки.
 */
public final class RequestHeaderDialog extends Dialog<Boolean> {

    private final DatePicker datePicker = new DatePicker();
    private final TextArea commentArea = new TextArea();

    public RequestHeaderDialog(Window owner, SupplyRequest request,
                               BiConsumer<LocalDate, String> saver) {
        initOwner(owner);
        setTitle("Заявка №" + request.id());
        setHeaderText("Дата и комментарий заявки");
        getDialogPane().getButtonTypes().addAll(
                new ButtonType("Сохранить", ButtonBar.ButtonData.OK_DONE),
                new ButtonType("Отмена", ButtonBar.ButtonData.CANCEL_CLOSE));
        UiStyles.apply(getDialogPane());

        datePicker.setConverter(UiComponents.dateConverter());
        datePicker.setPromptText("дд.мм.гггг");
        datePicker.setValue(request.requestDate());
        commentArea.setText(request.comment() == null ? "" : request.comment());
        commentArea.setPromptText("Необязательный комментарий");
        commentArea.setPrefRowCount(4);
        commentArea.setWrapText(true);

        VBox content = new VBox(14,
                UiComponents.field("Дата заявки", datePicker),
                UiComponents.field("Комментарий", commentArea),
                UiComponents.hint("Дату и комментарий можно изменить только у новой заявки."));
        content.setPadding(new Insets(4, 0, 0, 0));
        getDialogPane().setContent(content);
        getDialogPane().setPrefWidth(560);

        getDialogPane().lookupButton(getDialogPane().getButtonTypes().getFirst())
                .addEventFilter(ActionEvent.ACTION, event -> {
                    try {
                        if (datePicker.getValue() == null) {
                            throw new ValidationException("Дата заявки обязательна.");
                        }
                        String comment = commentArea.getText() == null
                                || commentArea.getText().isBlank() ? null : commentArea.getText();
                        saver.accept(datePicker.getValue(), comment);
                        setResult(Boolean.TRUE);
                    } catch (RuntimeException e) {
                        Alerts.error(getDialogPane().getScene().getWindow(),
                                "Не удалось изменить заявку", e);
                        event.consume();
                    }
                });
    }
}
