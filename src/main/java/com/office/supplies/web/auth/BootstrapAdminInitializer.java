package com.office.supplies.web.auth;

/* REST flow: При старте API создаёт начальный admin при заданных настройках; выполняется до обработки запросов. */

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class BootstrapAdminInitializer implements ApplicationRunner {

    private final AuthProperties properties;
    private final AuthService authService;

    public BootstrapAdminInitializer(AuthProperties properties, AuthService authService) {
        this.properties = properties;
        this.authService = authService;
    }

    @Override
    public void run(ApplicationArguments args) {
        String username = properties.getBootstrapAdminUsername();
        String password = properties.getBootstrapAdminPassword();
        boolean hasUsername = username != null && !username.isBlank();
        boolean hasPassword = password != null && !password.isBlank();
        if (hasUsername != hasPassword) {
            throw new IllegalStateException(
                    "Configure both app.auth.bootstrap-admin-username and app.auth.bootstrap-admin-password, or neither.");
        }
        if (hasUsername) {
            authService.createBootstrapAdmin(username, password);
        }
    }
}
