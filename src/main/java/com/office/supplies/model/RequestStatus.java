package com.office.supplies.model;

import java.util.EnumSet;
import java.util.Set;
import java.util.StringJoiner;

/**
 * Статус заявки и допустимые переходы между статусами.
 * Переходы являются частью бизнес-логики и проверяются сервисом.
 */
public enum RequestStatus {
    NEW("Новая"),
    APPROVED("Согласована"),
    REJECTED("Отклонена"),
    COMPLETED("Выполнена"),
    CANCELLED("Отменена");

    private final String displayName;

    RequestStatus(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }

    public Set<RequestStatus> allowedTransitions() {
        return switch (this) {
            case NEW -> EnumSet.of(APPROVED, REJECTED, CANCELLED);
            case APPROVED -> EnumSet.of(COMPLETED, CANCELLED);
            case REJECTED, COMPLETED, CANCELLED -> EnumSet.noneOf(RequestStatus.class);
        };
    }

    public boolean canTransitionTo(RequestStatus target) {
        return target != null && allowedTransitions().contains(target);
    }

    public String allowedTransitionsText() {
        StringJoiner joiner = new StringJoiner(", ");
        for (RequestStatus status : allowedTransitions()) {
            joiner.add(status.displayName());
        }
        return joiner.length() == 0 ? "нет" : joiner.toString();
    }

    public boolean isEditable() {
        return this == NEW;
    }

    public boolean isTerminal() {
        return allowedTransitions().isEmpty();
    }

    public static RequestStatus fromDatabase(String value) {
        return RequestStatus.valueOf(value);
    }
}
