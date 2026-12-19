package com.office.supplies.web.mobile;

/* REST flow: Пишет в журнал аудита каждый успешный изменяющий HTTP-запрос после его выполнения. */

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

public class AuditTrailFilter extends OncePerRequestFilter {

    private final AuditService auditService;

    public AuditTrailFilter(AuditService auditService) {
        this.auditService = auditService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String method = request.getMethod();
        String path = request.getRequestURI().substring(request.getContextPath().length());
        boolean mutating = "POST".equals(method) || "PUT".equals(method)
                || "PATCH".equals(method) || "DELETE".equals(method);
        boolean excluded = path.startsWith("/api/auth/login")
                || path.startsWith("/api/auth/refresh")
                || path.startsWith("/api/auth/logout");
        if (!mutating || excluded || !path.startsWith("/api/")) {
            filterChain.doFilter(request, response);
            return;
        }
        try {
            filterChain.doFilter(request, response);
        } finally {
            if (response.getStatus() < 400) {
                auditService.record(SecurityUtils.currentActor(), method,
                        entityType(path), entityId(path),
                        method + " " + path + " -> " + response.getStatus());
            }
        }
    }

    private static String entityType(String path) {
        String[] segments = path.split("/");
        return segments.length > 2 ? segments[2] : "API";
    }

    private static Long entityId(String path) {
        String[] segments = path.split("/");
        if (segments.length > 3) {
            try {
                return Long.parseLong(segments[3]);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }
}
