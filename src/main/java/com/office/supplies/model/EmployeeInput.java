package com.office.supplies.model;

public record EmployeeInput(
        String fullName,
        String email,
        String department,
        String position
) {
}
