package com.office.supplies.web.auth;

import java.time.Instant;

public record UserAccount(
        long id,
        String username,
        String passwordHash,
        AccountRole role,
        boolean mustChangePassword,
        Instant lockedUntil) {
}
