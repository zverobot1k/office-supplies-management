package com.office.supplies.model;

/* REST flow: Внутренняя команда создания/изменения сотрудника: ApiMapper создаёт её из REST DTO, затем EmployeeController передаёт EmployeeService. */

public record EmployeeInput(
        String fullName,
        String email,
        String department,
        String position
) {
}
