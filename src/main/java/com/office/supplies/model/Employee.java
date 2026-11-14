package com.office.supplies.model;

import java.time.LocalDateTime;

public record Employee(
        long id,
        String fullName,
        String email,
        String department,
        String position,
        boolean active,
        LocalDateTime createdAt
) {
}
