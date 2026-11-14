package com.office.supplies.model;

public enum EmployeeSortField {
    FULL_NAME("По ФИО"),
    DEPARTMENT("По отделу"),
    ACTIVE("По активности"),
    CREATED_AT("По дате добавления");

    private final String displayName;

    EmployeeSortField(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
