package com.office.supplies.web.auth;

/* REST flow: Роли пользователя для Security: AuthService выдаёт их, фильтр помещает в контекст, SecurityConfiguration ограничивает маршруты. */

public enum AccountRole {
    VIEWER,
    EDITOR,
    ADMIN
}
