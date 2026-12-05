package com.office.supplies.model;

/* REST flow: Направление сортировки query-запроса: REST связывает его с фильтром, репозиторий использует при чтении. */

public enum SortDirection {
    ASC("По возрастанию"),
    DESC("По убыванию");

    private final String displayName;

    SortDirection(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
