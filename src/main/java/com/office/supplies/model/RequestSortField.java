package com.office.supplies.model;

/* REST flow: Допустимое поле сортировки заявок: Spring преобразует query-параметр, далее REST-контроллер включает его в RequestFilter. */

public enum RequestSortField {
    DATE("По дате заявки"),
    STATUS("По статусу"),
    TOTAL("По сумме"),
    EMPLOYEE("По сотруднику"),
    ID("По номеру");

    private final String displayName;

    RequestSortField(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
