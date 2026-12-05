package com.office.supplies.model;

/* REST flow: Допустимое поле сортировки сотрудников: Spring преобразует query-параметр, далее REST-контроллер включает его в EmployeeFilter. */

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
