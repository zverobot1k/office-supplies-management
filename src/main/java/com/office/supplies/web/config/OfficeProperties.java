package com.office.supplies.web.config;

/* REST flow: Настройки приложения, которые Spring внедряет в конфигурацию и сервисы до обработки REST-запросов. */

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.file.Path;

/**
 * Типобезопасная конфигурация прикладных настроек.
 *
 * <p>Spring Boot связывает свойства с префиксом {@code app}:
 * {@code app.export-dir} или {@code app.exportDir} (relaxed binding)
 * попадут в поле {@link #exportDir}. Значение по умолчанию — {@code exports}.</p>
 */
@ConfigurationProperties(prefix = "app")
public class OfficeProperties {

    private Path exportDir = Path.of("exports");

    public Path getExportDir() {
        return exportDir;
    }

    public void setExportDir(Path exportDir) {
        this.exportDir = exportDir == null ? Path.of("exports") : exportDir;
    }
}
