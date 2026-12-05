package com.office.supplies.web;

/* REST flow: Старт Spring Boot: поднимает Spring MVC и сканирует REST-контроллеры и конфигурацию. Перед запросами; далее запрос проходит через Security и MVC. */

import com.office.supplies.web.config.OfficeProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/**
 * Точка входа Spring Boot-приложения (КР №3).
 *
 * <p>Сканирование начинается с корневого пакета {@code com.office.supplies},
 * поэтому Spring находит REST-контроллеры, конфигурацию и advice-классы.
 * Классы предметной области не аннотированы: они создаются как бины
 * в {@link com.office.supplies.web.config.CoreConfiguration}.</p>
 */
@SpringBootApplication(scanBasePackages = "com.office.supplies")
@EnableConfigurationProperties(OfficeProperties.class)
public class OfficeSuppliesSpringApplication {

    public static void main(String[] args) {
        SpringApplication.run(OfficeSuppliesSpringApplication.class, args);
    }
}
