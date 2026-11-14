package com.office.supplies.model;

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
