package com.office.supplies.ui.javafx;

import com.office.supplies.model.Employee;
import com.office.supplies.model.EmployeeInput;
import com.office.supplies.ui.javafx.support.Alerts;
import com.office.supplies.ui.javafx.support.UiComponents;
import com.office.supplies.ui.javafx.support.UiStyles;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.stage.Window;

import java.util.function.Function;

/**
 * Диалог создания и редактирования сотрудника.
 * Сохранение выполняет переданный сценарий контроллера, поэтому диалог
 * остаётся открытым при ошибке бизнес-валидации.
 */
public final class EmployeeDialog extends Dialog<Employee> {

    private final TextField fullNameField = new TextField();
    private final TextField emailField = new TextField();
    private final TextField departmentField = new TextField();
    private final TextField positionField = new TextField();

    public EmployeeDialog(Window owner, Employee current, Function<EmployeeInput, Employee> saver) {
        initOwner(owner);
        setTitle(current == null ? "Новый сотрудник" : "Редактирование сотрудника");
        setHeaderText(current == null
                ? "Добавьте сотрудника в справочник"
                : "Измените данные сотрудника");
        getDialogPane().getButtonTypes().addAll(
                new ButtonType("Сохранить", ButtonBar.ButtonData.OK_DONE),
                new ButtonType("Отмена", ButtonBar.ButtonData.CANCEL_CLOSE));
        UiStyles.apply(getDialogPane());

        fullNameField.setPromptText("Фамилия Имя Отчество");
        emailField.setPromptText("name@company.ru");
        departmentField.setPromptText("Например, Бухгалтерия");
        positionField.setPromptText("Например, Бухгалтер");

        if (current != null) {
            fullNameField.setText(current.fullName());
            emailField.setText(current.email());
            departmentField.setText(current.department());
            positionField.setText(current.position());
        }

        GridPane grid = new GridPane();
        grid.setHgap(16);
        grid.setVgap(14);
        grid.setPadding(new Insets(4, 0, 0, 0));
        grid.add(UiComponents.field("ФИО", fullNameField), 0, 0, 2, 1);
        grid.add(UiComponents.field("Email", emailField), 0, 1, 2, 1);
        grid.add(UiComponents.field("Отдел", departmentField), 0, 2, 1, 1);
        grid.add(UiComponents.field("Должность", positionField), 1, 2, 1, 1);
        grid.add(UiComponents.hint("Email должен быть уникальным. "
                + "Сотрудника с заявками удалить нельзя — используйте деактивацию."), 0, 3, 2, 1);

        getDialogPane().setContent(grid);
        getDialogPane().setPrefWidth(580);
        getDialogPane().lookupButton(getDialogPane().getButtonTypes().getFirst())
                .addEventFilter(ActionEvent.ACTION, event -> {
                    try {
                        EmployeeInput input = new EmployeeInput(
                                fullNameField.getText(),
                                emailField.getText(),
                                departmentField.getText(),
                                positionField.getText());
                        setResult(saver.apply(input));
                    } catch (RuntimeException e) {
                        Alerts.error(getDialogPane().getScene().getWindow(),
                                "Проверьте данные сотрудника", e);
                        event.consume();
                    }
                });
    }
}
