package com.office.supplies.ui.javafx;

import com.office.supplies.exception.ValidationException;
import com.office.supplies.model.SupplyItemInput;
import com.office.supplies.ui.javafx.support.Alerts;
import com.office.supplies.ui.javafx.support.UiComponents;
import com.office.supplies.ui.javafx.support.UiStyles;
import com.office.supplies.util.InputParsers;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.layout.GridPane;
import javafx.stage.Window;

import java.math.BigDecimal;
import java.util.List;
import java.util.function.UnaryOperator;

/**
 * Диалог добавления и редактирования позиции заявки.
 */
public final class ItemDialog extends Dialog<SupplyItemInput> {

    private static final List<String> CATEGORIES = List.of(
            "Канцелярия", "Бумага", "Картриджи и тонеры", "Бытовая химия",
            "Мебель", "Техника", "Расходные материалы", "Прочее");
    private static final List<String> UNITS = List.of(
            "шт.", "упак.", "пачка", "коробка", "рулон", "л", "кг", "компл.");

    private final TextField nameField = new TextField();
    private final ComboBox<String> categoryBox = new ComboBox<>();
    private final Spinner<Integer> quantitySpinner = new Spinner<>(1, 100_000, 1);
    private final ComboBox<String> unitBox = new ComboBox<>();
    private final TextField priceField = new TextField();

    public ItemDialog(Window owner, SupplyItemInput current) {
        initOwner(owner);
        setTitle(current == null ? "Новая позиция" : "Редактирование позиции");
        setHeaderText(current == null
                ? "Добавьте материал в заявку"
                : "Измените параметры позиции");
        getDialogPane().getButtonTypes().addAll(
                new ButtonType("Сохранить", ButtonBar.ButtonData.OK_DONE),
                new ButtonType("Отмена", ButtonBar.ButtonData.CANCEL_CLOSE));
        UiStyles.apply(getDialogPane());

        nameField.setPromptText("Например, бумага А4 80 г/м²");
        categoryBox.setEditable(true);
        categoryBox.getItems().setAll(CATEGORIES);
        unitBox.setEditable(true);
        unitBox.getItems().setAll(UNITS);
        unitBox.setValue("шт.");
        quantitySpinner.setEditable(true);

        UnaryOperator<TextFormatter.Change> integerFilter = change ->
                change.getControlNewText().matches("\\d{0,6}") ? change : null;
        quantitySpinner.getEditor().setTextFormatter(new TextFormatter<>(integerFilter));
        UnaryOperator<TextFormatter.Change> moneyFilter = change ->
                change.getControlNewText().matches("[\\d\\s.,₽]{0,20}") ? change : null;
        priceField.setTextFormatter(new TextFormatter<>(moneyFilter));
        priceField.setPromptText("0,00");

        if (current != null) {
            nameField.setText(current.name());
            categoryBox.setValue(current.category());
            quantitySpinner.getValueFactory().setValue(current.quantity());
            unitBox.setValue(current.unit());
            priceField.setText(current.unitPrice().toPlainString());
        }

        GridPane grid = new GridPane();
        grid.setHgap(16);
        grid.setVgap(14);
        grid.setPadding(new Insets(4, 0, 0, 0));
        grid.add(UiComponents.field("Наименование", nameField), 0, 0, 4, 1);
        grid.add(UiComponents.field("Категория", categoryBox), 0, 1, 2, 1);
        grid.add(UiComponents.field("Единица измерения", unitBox), 2, 1, 2, 1);
        grid.add(UiComponents.field("Количество", quantitySpinner), 0, 2, 2, 1);
        grid.add(UiComponents.field("Цена за единицу, ₽", priceField), 2, 2, 2, 1);
        Label hint = UiComponents.hint("Сумма строки рассчитывается автоматически. "
                + "Цену можно вводить с запятой или точкой.");
        grid.add(hint, 0, 3, 4, 1);

        getDialogPane().setContent(grid);
        getDialogPane().setPrefWidth(620);
        getDialogPane().lookupButton(getDialogPane().getButtonTypes().getFirst())
                .addEventFilter(ActionEvent.ACTION, event -> {
                    try {
                        SupplyItemInput input = buildInput();
                        setResult(input);
                    } catch (RuntimeException e) {
                        Alerts.error(getDialogPane().getScene().getWindow(),
                                "Проверьте данные позиции", e);
                        event.consume();
                    }
                });
    }

    private SupplyItemInput buildInput() {
        String name = nameField.getText() == null ? "" : nameField.getText().trim();
        String category = categoryBox.getEditor().getText() == null
                ? "" : categoryBox.getEditor().getText().trim();
        String unit = unitBox.getEditor().getText() == null
                ? "" : unitBox.getEditor().getText().trim();
        if (name.isEmpty()) {
            throw new ValidationException("Укажите наименование позиции.");
        }
        if (category.isEmpty()) {
            throw new ValidationException("Укажите категорию.");
        }
        if (unit.isEmpty()) {
            throw new ValidationException("Укажите единицу измерения.");
        }
        int quantity;
        try {
            quantity = Integer.parseInt(quantitySpinner.getEditor().getText().trim());
        } catch (NumberFormatException e) {
            throw new ValidationException("Количество должно быть целым числом.");
        }
        if (quantity < 1) {
            throw new ValidationException("Количество должно быть не меньше 1.");
        }
        BigDecimal price = InputParsers.parseDecimal(priceField.getText(), "Цена за единицу");
        if (price.compareTo(BigDecimal.ZERO) < 0) {
            throw new ValidationException("Цена не может быть отрицательной.");
        }
        return new SupplyItemInput(name, category, quantity, unit, price);
    }
}
