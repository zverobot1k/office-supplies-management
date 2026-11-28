package com.office.supplies.web.auth;

public record AuthPrincipal(String username, AccountRole role, boolean mustChangePassword) {
}
