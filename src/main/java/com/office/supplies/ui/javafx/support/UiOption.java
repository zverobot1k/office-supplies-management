package com.office.supplies.ui.javafx.support;

/**
 * Элемент выпадающего списка с отдельной подписью и значением.
 * Значение {@code null} используется для пункта «все».
 */
public record UiOption<T>(String label, T value) {

    public static <T> UiOption<T> all(String label) {
        return new UiOption<>(label, null);
    }

    @Override
    public String toString() {
        return label;
    }
}
