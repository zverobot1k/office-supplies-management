package com.office.supplies.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.office.supplies.web.auth.AccountRole;
import com.office.supplies.web.auth.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.springframework.security.test.context.support.WithMockUser;

import java.nio.file.Path;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Полный интеграционный тест Spring Boot: реальный PostgreSQL в Testcontainers,
 * реальные Hibernate-репозитории, сервисы, валидация, обработка ошибок и Excel.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
@WithMockUser(username = "test-admin", roles = "ADMIN")
class SpringApiIntegrationTest {

    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("office_supplies")
                    .withUsername("office")
                    .withPassword("office");

    @DynamicPropertySource
    static void configureApplication(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("app.auth.jwt-secret",
                () -> "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=");
        registry.add("app.export-dir",
                () -> Path.of("target", "test-exports").toAbsolutePath().toString());
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private AuthService authService;

    @BeforeEach
    void cleanDatabase() {
        jdbcTemplate.execute("TRUNCATE supply_items, supply_requests, employees RESTART IDENTITY CASCADE");
    }

    @Test
    void dashboardEntryPointIsPublic() throws Exception {
        mockMvc.perform(get("/").with(SecurityMockMvcRequestPostProcessors.anonymous()))
                .andExpect(status().isOk());
    }

    @Test
    void dashboardResourceIsServedAsHtmlWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/index.html").with(SecurityMockMvcRequestPostProcessors.anonymous()))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "Office Supplies Management")));
    }

    @Test
    void openApiDocumentsBearerAuthenticationAndOperationTags() throws Exception {
        MvcResult result = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode openApi = objectMapper.readTree(result.getResponse().getContentAsString());

        assertThat(openApi.at("/components/securitySchemes/bearerAuth/type").asText()).isEqualTo("http");
        assertThat(openApi.at("/components/securitySchemes/bearerAuth/scheme").asText()).isEqualTo("bearer");
        assertThat(openApi.at("/paths/~1api~1auth~1login/post/summary").asText()).isEqualTo("Войти");
        assertThat(openApi.at("/paths/~1api~1requests/get/summary").asText()).isEqualTo("Список заявок");
        assertThat(openApi.at("/paths/~1api~1auth~1login/post/security").isMissingNode()).isTrue();
        assertThat(openApi.at("/paths/~1api~1auth~1me/get/security/0/bearerAuth").isArray()).isTrue();
    }

    @Test
    void fullApiLifecycleWorksAgainstPostgres() throws Exception {
        long employeeId = createEmployee("Анна Иванова", "anna@example.ru");
        long requestId = createRequest(employeeId, "Плановый заказ");

        mockMvc.perform(get("/api/requests/{id}", requestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("NEW"))
                .andExpect(jsonPath("$.statusName").value("Новая"))
                .andExpect(jsonPath("$.itemCount").value(2))
                .andExpect(jsonPath("$.total").value(999.80))
                .andExpect(jsonPath("$.editable").value(true))
                .andExpect(jsonPath("$.deletable").value(true));

        mockMvc.perform(post("/api/requests/{id}/items", requestId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Степлер",
                                  "category": "Канцелярия",
                                  "quantity": 1,
                                  "unit": "шт.",
                                  "unitPrice": 500.00
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lineTotal").value(500.00));

        mockMvc.perform(patch("/api/requests/{id}/status", requestId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"APPROVED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.editable").value(false))
                .andExpect(jsonPath("$.deletable").value(false));

        mockMvc.perform(post("/api/requests/{id}/items", requestId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Маркер",
                                  "category": "Канцелярия",
                                  "quantity": 1,
                                  "unit": "шт.",
                                  "unitPrice": 50.00
                                }
                                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.title").value("Нарушение бизнес-правила"));

        mockMvc.perform(get("/api/statistics/overall"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.employeeCount").value(1))
                .andExpect(jsonPath("$.requestCount").value(1))
                .andExpect(jsonPath("$.itemCount").value(3));

        mockMvc.perform(get("/api/statistics/statuses"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.status == 'APPROVED')].requestCount").value(1));

        MvcResult export = mockMvc.perform(get("/api/export/requests.xlsx"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .andReturn();
        assertThat(export.getResponse().getContentAsByteArray()).hasSizeGreaterThan(1_000);

        mockMvc.perform(delete("/api/employees/{id}", employeeId))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(
                        org.hamcrest.Matchers.containsString("есть заявки")));

        long secondRequestId = createRequest(employeeId, "Вторая заявка");
        mockMvc.perform(delete("/api/requests/{id}", secondRequestId))
                .andExpect(status().isNoContent());

        mockMvc.perform(patch("/api/requests/{id}/status", requestId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CANCELLED\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/requests/{id}", requestId))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/employees/{id}", employeeId))
                .andExpect(status().isNoContent());
    }

    @Test
    void seedEndpointFillsEmptyDatabaseAndRejectsSecondRun() throws Exception {
        mockMvc.perform(post("/api/admin/seed"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.employees").value(11))
                .andExpect(jsonPath("$.requests").value(14))
                .andExpect(jsonPath("$.items").value(38));

        mockMvc.perform(post("/api/admin/seed"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.title").value("Нарушение бизнес-правила"));
    }

    @Test
    void validationErrorsAreReturnedAsProblemDetails() throws Exception {
        mockMvc.perform(post("/api/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "",
                                  "email": "bad",
                                  "department": "",
                                  "position": ""
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Ошибка валидации"))
                .andExpect(jsonPath("$.errors.fullName").exists())
                .andExpect(jsonPath("$.errors.email").exists());
    }

    @Test
    void temporaryPasswordMustBeChangedAndViewerCannotWrite() throws Exception {
        String username = "viewer-" + UUID.randomUUID();
        String initialPassword = "Temp-Password-9!";
        authService.createAccount(username, initialPassword, AccountRole.VIEWER);

        JsonNode login = objectMapper.readTree(mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                java.util.Map.of("username", username, "password", initialPassword))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        String forcedToken = login.get("accessToken").asText();

        mockMvc.perform(get("/api/employees").header("Authorization", "Bearer " + forcedToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/auth/change-password")
                        .header("Authorization", "Bearer " + forcedToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"Temp-Password-9!",
                                 "newPassword":"New-Strong-Pass9!"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(false))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        JsonNode changedLogin = objectMapper.readTree(mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"%s","password":"New-Strong-Pass9!"}
                                """.formatted(username)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        String viewerToken = changedLogin.get("accessToken").asText();
        mockMvc.perform(get("/api/employees").header("Authorization", "Bearer " + viewerToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/employees")
                        .header("Authorization", "Bearer " + viewerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void refreshRotatesAndLogoutRevokesRefreshSession() throws Exception {
        String username = "refresh-" + UUID.randomUUID();
        String password = "Temp-Password-9!";
        authService.createAccount(username, password, AccountRole.EDITOR);
        JsonNode login = objectMapper.readTree(mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                java.util.Map.of("username", username, "password", password))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        String oldRefresh = login.get("refreshToken").asText();
        JsonNode rotated = objectMapper.readTree(mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(java.util.Map.of("refreshToken", oldRefresh))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        String newRefresh = rotated.get("refreshToken").asText();
        assertThat(newRefresh).isNotEqualTo(oldRefresh);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT token_hash FROM auth_sessions WHERE revoked_at IS NULL AND user_id = "
                        + "(SELECT id FROM app_users WHERE username = ?)",
                String.class, username)).hasSize(64).isNotEqualTo(newRefresh);
        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(java.util.Map.of("refreshToken", oldRefresh))))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(java.util.Map.of("refreshToken", newRefresh))))
                .andExpect(status().isNoContent());
        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(java.util.Map.of("refreshToken", newRefresh))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void fiveFailedLoginsLockAccountAndDoNotRevealAccountState() throws Exception {
        String username = "locked-" + UUID.randomUUID();
        String password = "Temp-Password-9!";
        authService.createAccount(username, password, AccountRole.VIEWER);
        for (int attempt = 0; attempt < 5; attempt++) {
            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"username":"%s","password":"wrong"}
                                    """.formatted(username)))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.detail").value(
                            "Invalid username, password, or refresh token."));
        }
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"%s","password":"%s"}
                                """.formatted(username, password)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminCanCreateAccountsButPasswordsAreNeverReturned() throws Exception {
        String adminUsername = "admin-" + UUID.randomUUID();
        String adminPassword = "Bootstrap-Password-9!";
        authService.createBootstrapAdmin(adminUsername, adminPassword);
        JsonNode forcedLogin = objectMapper.readTree(mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                java.util.Map.of("username", adminUsername, "password", adminPassword))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        String forcedToken = forcedLogin.get("accessToken").asText();
        mockMvc.perform(post("/api/auth/change-password")
                        .header("Authorization", "Bearer " + forcedToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"Bootstrap-Password-9!",
                                 "newPassword":"Admin-Changed-Password-8!"}
                                """))
                .andExpect(status().isOk());

        JsonNode adminLogin = objectMapper.readTree(mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"%s","password":"Admin-Changed-Password-8!"}
                                """.formatted(adminUsername)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        String createdUsername = "created-" + UUID.randomUUID();
        mockMvc.perform(post("/api/auth/accounts")
                        .header("Authorization", "Bearer " + adminLogin.get("accessToken").asText())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"%s","password":"Initial-Password-8!",
                                 "role":"EDITOR"}
                                """.formatted(createdUsername)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("EDITOR"))
                .andExpect(jsonPath("$.mustChangePassword").value(true))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
        String passwordHash = jdbcTemplate.queryForObject(
                "SELECT password_hash FROM app_users WHERE username = ?", String.class, createdUsername);
        assertThat(passwordHash).startsWith("$2").isNotEqualTo("Initial-Password-8!");
    }

    private long createEmployee(String fullName, String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "%s",
                                  "email": "%s",
                                  "department": "Административный отдел",
                                  "position": "Офис-менеджер"
                                }
                                """.formatted(fullName, email)))
                .andExpect(status().isCreated())
                .andReturn();
        return idFrom(result);
    }

    private long createRequest(long employeeId, String comment) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "employeeId": %d,
                                  "requestDate": "2026-11-14",
                                  "comment": "%s",
                                  "items": [
                                    {
                                      "name": "Бумага А4",
                                      "category": "Бумага",
                                      "quantity": 2,
                                      "unit": "пачка",
                                      "unitPrice": 349.90
                                    },
                                    {
                                      "name": "Ручка синяя",
                                      "category": "Канцелярия",
                                      "quantity": 3,
                                      "unit": "шт.",
                                      "unitPrice": 100.00
                                    }
                                  ]
                                }
                                """.formatted(employeeId, comment)))
                .andExpect(status().isCreated())
                .andReturn();
        return idFrom(result);
    }

    private long idFrom(MvcResult result) throws Exception {
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        return body.get("id").asLong();
    }
}
