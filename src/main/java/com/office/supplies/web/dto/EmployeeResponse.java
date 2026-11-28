package com.office.supplies.web.dto;

import java.time.LocalDateTime;

public record EmployeeResponse(
        long id,
        String fullName,
        String email,
        String department,
        String position,
        boolean active,
        LocalDateTime createdAt
) {
}
