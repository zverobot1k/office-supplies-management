package com.office.supplies.ui.javafx.support;

import com.office.supplies.model.RequestStatus;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.function.Function;

/**
 * Небольшие переиспользуемые элементы JavaFX-интерфейса.
 */
public final class UiComponents {

    private static final DateTimeFormatter DATE_INPUT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private UiComponents() {
    }

    public static Region spacer() {
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        return spacer;
    }

    public static VBox field(String label, Node control) {
        Label caption = new Label(label);
        caption.getStyleClass().add("field-label");
        VBox box = new VBox(6, caption, control);
        box.getStyleClass().add("field");
        return box;
    }

    public static Label sectionTitle(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("section-title");
        return label;
    }

    public static Label hint(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("hint");
        label.setWrapText(true);
        return label;
    }

    public static Label statusBadge(RequestStatus status) {
        Label label = new Label(status.displayName());
        label.getStyleClass().addAll("badge", "status-" + status.name().toLowerCase());
        return label;
    }

    public static Label activeBadge(boolean active) {
        Label label = new Label(active ? "Активен" : "Неактивен");
        label.getStyleClass().addAll("badge", active ? "badge-active" : "badge-inactive");
        return label;
    }

    public static StringConverter<LocalDate> dateConverter() {
        return new StringConverter<>() {
            @Override
            public String toString(LocalDate value) {
                return value == null ? "" : Formats.date(value);
            }

            @Override
            public LocalDate fromString(String text) {
                if (text == null || text.isBlank()) {
                    return null;
                }
                try {
                    return LocalDate.parse(text.trim(), DATE_INPUT);
                } catch (DateTimeParseException e) {
                    return null;
                }
            }
        };
    }

    public static <S> TableColumn<S, String> textColumn(String title, double width,
                                                        Function<S, String> getter) {
        TableColumn<S, String> column = new TableColumn<>(title);
        column.setPrefWidth(width);
        column.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(getter.apply(cell.getValue())));
        return column;
    }

    public static <S> TableColumn<S, LocalDate> dateColumn(String title, double width,
                                                           Function<S, LocalDate> getter) {
        TableColumn<S, LocalDate> column = new TableColumn<>(title);
        column.setPrefWidth(width);
        column.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(getter.apply(cell.getValue())));
        column.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(LocalDate item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : Formats.date(item));
            }
        });
        return column;
    }

    public static <S> TableColumn<S, LocalDateTime> dateTimeColumn(String title, double width,
                                                                   Function<S, LocalDateTime> getter) {
        TableColumn<S, LocalDateTime> column = new TableColumn<>(title);
        column.setPrefWidth(width);
        column.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(getter.apply(cell.getValue())));
        column.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(LocalDateTime item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : Formats.dateTime(item));
            }
        });
        return column;
    }

    public static <S> TableColumn<S, BigDecimal> moneyColumn(String title, double width,
                                                             Function<S, BigDecimal> getter) {
        TableColumn<S, BigDecimal> column = new TableColumn<>(title);
        column.setPrefWidth(width);
        column.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(getter.apply(cell.getValue())));
        column.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(BigDecimal item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : Formats.money(item));
                setAlignment(Pos.CENTER_RIGHT);
            }
        });
        column.setStyle("-fx-alignment: CENTER-RIGHT;");
        return column;
    }

    public static <S> TableColumn<S, Number> numberColumn(String title, double width,
                                                          Function<S, Number> getter) {
        TableColumn<S, Number> column = new TableColumn<>(title);
        column.setPrefWidth(width);
        column.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(getter.apply(cell.getValue())));
        column.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(Number item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : Formats.number(item.longValue()));
                setAlignment(Pos.CENTER_RIGHT);
            }
        });
        column.setStyle("-fx-alignment: CENTER-RIGHT;");
        return column;
    }

    public static <S> TableColumn<S, RequestStatus> statusColumn(String title, double width,
                                                                 Function<S, RequestStatus> getter) {
        TableColumn<S, RequestStatus> column = new TableColumn<>(title);
        column.setPrefWidth(width);
        column.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(getter.apply(cell.getValue())));
        column.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(RequestStatus item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                } else {
                    setText(null);
                    setGraphic(statusBadge(item));
                }
            }
        });
        return column;
    }

    public static <S> TableColumn<S, Boolean> activeColumn(String title, double width,
                                                           Function<S, Boolean> getter) {
        TableColumn<S, Boolean> column = new TableColumn<>(title);
        column.setPrefWidth(width);
        column.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(getter.apply(cell.getValue())));
        column.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(Boolean item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                } else {
                    setText(null);
                    setGraphic(activeBadge(item));
                }
            }
        });
        return column;
    }
}
