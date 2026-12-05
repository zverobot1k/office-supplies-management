package com.office.supplies.web.auth;

/* REST flow: Представляет проверенную личность/роль в SecurityContext; JwtAuthenticationFilter создаёт principal, защищённые контроллеры получают его. */

public record AuthPrincipal(String username, AccountRole role, boolean mustChangePassword) {
}
