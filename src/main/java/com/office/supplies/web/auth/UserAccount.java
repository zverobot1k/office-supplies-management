package com.office.supplies.web.auth;

/* REST flow: Внутренняя модель аккаунта между AuthService и AuthAccountRepository; AuthController формирует из неё публичный UserResponse. */

import java.time.Instant;

public record UserAccount(
        long id,
        String username,
        String passwordHash,
        AccountRole role,
        boolean mustChangePassword,
        boolean enabled,
        Instant lockedUntil) {
}
