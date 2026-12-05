package com.office.supplies.web.config;

/* REST flow: Описывает OpenAPI и Bearer JWT для Swagger UI; влияет на документацию/Authorize, не обрабатывает сами API-запросы. */

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.tags.Tag;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Метаданные OpenAPI. Swagger UI доступен по адресу /swagger-ui.html,
 * JSON-спецификация — /v3/api-docs.
 */
@Configuration
public class OpenApiConfiguration {

    @Bean
    public OpenAPI officeSuppliesOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Office Supplies Management API")
                        .version("1.0.0")
                        .description("""
                                API системы управления сотрудниками и заявками на офисные материалы.

                                Аутентификация: выполните POST /api/auth/login и нажмите Authorize.
                                Вставьте accessToken без префикса Bearer — Swagger добавит его сам.
                                Access-токен краткоживущий; для новой пары токенов используйте
                                POST /api/auth/refresh. Ошибки API возвращаются в формате Problem Details.

                                Роли: VIEWER — чтение; EDITOR — чтение и изменение данных;
                                ADMIN — все операции, включая учётные записи и демо-данные.
                                """)
                        .contact(new Contact()
                                .name("Office Supplies Management")
                                .url("https://github.com/zverobot1k/office-supplies-management")))
                .components(new Components()
                        .addSecuritySchemes("bearerAuth", new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Краткоживущий access JWT, полученный через /api/auth/login.")))
                .addTagsItem(new Tag().name("Аутентификация")
                        .description("Вход, обновление/отзыв refresh-сессии, текущий пользователь и пароли."))
                .addTagsItem(new Tag().name("Учётные записи")
                        .description("Администрирование пользователей и назначение ролей."))
                .addTagsItem(new Tag().name("Сотрудники")
                        .description("Справочник сотрудников: поиск, создание, изменение активности и удаление."))
                .addTagsItem(new Tag().name("Заявки")
                        .description("Заявки и позиции; операции редактирования подчиняются статусу заявки."))
                .addTagsItem(new Tag().name("Статистика")
                        .description("Сводки и агрегаты по заявкам, сотрудникам и категориям."))
                .addTagsItem(new Tag().name("Экспорт")
                        .description("Формирование Excel-файла по фильтрам заявок."))
                .addTagsItem(new Tag().name("Администрирование")
                        .description("Административные операции с демонстрационными данными."));
    }
}
