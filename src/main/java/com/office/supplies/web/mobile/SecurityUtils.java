package com.office.supplies.web.mobile;

/* REST flow: Достаёт логин/роль текущего пользователя из SecurityContext для аудита и авторства заметок. */

import com.office.supplies.web.auth.AccountRole;
import com.office.supplies.web.auth.AuthPrincipal;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public final class SecurityUtils {

    private SecurityUtils() {
    }

    public static String currentActor() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || authentication instanceof AnonymousAuthenticationToken) {
            return "system";
        }
        if (authentication.getPrincipal() instanceof AuthPrincipal principal) {
            return principal.username();
        }
        String name = authentication.getName();
        return name == null || name.isBlank() ? "system" : name;
    }

    public static AccountRole currentRole() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return null;
        }
        if (authentication.getPrincipal() instanceof AuthPrincipal principal) {
            return principal.role();
        }
        return authentication.getAuthorities().stream()
                .map(authority -> authority.getAuthority())
                .filter(authority -> authority.startsWith("ROLE_"))
                .map(authority -> authority.substring("ROLE_".length()))
                .map(AccountRole::valueOf)
                .findFirst()
                .orElse(null);
    }

    public static boolean isAdmin() {
        return currentRole() == AccountRole.ADMIN;
    }
}
