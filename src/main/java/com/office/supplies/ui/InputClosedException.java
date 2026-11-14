package com.office.supplies.ui;

/**
 * Пользователь завершил ввод (Ctrl+D / конец пайпа). Используется для корректного выхода.
 */
public final class InputClosedException extends RuntimeException {

    public InputClosedException() {
        super("Поток ввода закрыт");
    }
}
