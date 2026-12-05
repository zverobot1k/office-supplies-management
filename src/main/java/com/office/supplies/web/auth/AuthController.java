package com.office.supplies.web.auth;

/* REST flow: HTTP-граница входа и управления аккаунтом: принимает auth DTO, вызывает AuthService и отдаёт токены/ответы; JWT-фильтр защищает остальные маршруты. */

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Аутентификация")
public class AuthController {

    private final AuthService authService;
    private final AuthAccountRepository accounts;

    public AuthController(AuthService authService, AuthAccountRepository accounts) {
        this.authService = authService;
        this.accounts = accounts;
    }

    @PostMapping("/login")
    @Operation(summary = "Войти", description = "Проверяет логин и пароль и выдаёт access JWT и refresh-токен.")
    public AuthService.TokenPair login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request.username(), request.password());
    }

    @PostMapping("/refresh")
    @Operation(summary = "Обновить токены", description = "Однократно меняет refresh-токен на новую пару токенов.")
    public AuthService.TokenPair refresh(@Valid @RequestBody RefreshRequest request) {
        return authService.refresh(request.refreshToken());
    }

    @PostMapping("/logout")
    @Operation(summary = "Выйти", description = "Отзывает refresh-сессию. Повторный запрос безопасен.")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@RequestBody(required = false) RefreshRequest request) {
        authService.logout(request == null ? null : request.refreshToken());
    }

    @GetMapping("/me")
    @Operation(summary = "Текущий пользователь", description = "Возвращает имя, роль и признак обязательной смены пароля.")
    @SecurityRequirement(name = "bearerAuth")
    public UserResponse currentUser(@AuthenticationPrincipal AuthPrincipal principal) {
        UserAccount user = accounts.findByUsername(principal.username()).orElseThrow(AuthFailureException::new);
        return UserResponse.from(user);
    }

    @PostMapping("/change-password")
    @Operation(summary = "Сменить пароль", description = "Требует текущий пароль; после смены отзывает все refresh-сессии.")
    @SecurityRequirement(name = "bearerAuth")
    public UserResponse changePassword(@AuthenticationPrincipal AuthPrincipal principal,
                                       @Valid @RequestBody ChangePasswordRequest request) {
        return UserResponse.from(authService.changePassword(
                principal.username(), request.currentPassword(), request.newPassword()));
    }

    @PostMapping("/accounts")
    @Operation(summary = "Создать учётную запись", description = "Создаёт пользователя с выбранной ролью и обязательной сменой временного пароля.",
            tags = "Учётные записи")
    @SecurityRequirement(name = "bearerAuth")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse createAccount(@Valid @RequestBody CreateAccountRequest request) {
        return UserResponse.from(authService.createAccount(
                request.username(), request.password(), request.role()));
    }

    @Schema(name = "LoginRequest", description = "Учётные данные пользователя.")
    public record LoginRequest(
            @Schema(description = "Логин пользователя.", example = "demo-admin")
            @NotBlank @Size(max = 80) String username,
            @Schema(description = "Пароль в открытом виде передаётся только в запросе входа.", example = "Str0ng-Passphrase!")
            @NotBlank @Size(max = 72) String password) {
    }

    @Schema(name = "RefreshRequest", description = "Refresh-токен текущей сессии.")
    public record RefreshRequest(
            @Schema(description = "Одноразовый refresh-токен.", example = "eyJ...refresh")
            @NotBlank @Size(max = 200) String refreshToken) {
    }

    @Schema(name = "ChangePasswordRequest", description = "Текущий и новый пароль.")
    public record ChangePasswordRequest(
            @Schema(description = "Действующий пароль.")
            @NotBlank @Size(max = 72) String currentPassword,
            @Schema(description = "12–72 UTF-8 байта; строчные и прописные буквы, цифра и спецсимвол.")
            @NotBlank @Size(max = 72) String newPassword) {
    }

    @Schema(name = "CreateAccountRequest", description = "Новая учётная запись; пароль потребуется сменить при первом входе.")
    public record CreateAccountRequest(
            @Schema(description = "Уникальный логин.", example = "warehouse-editor")
            @NotBlank @Size(min = 3, max = 80) String username,
            @Schema(description = "Временный пароль.", example = "Str0ng-Passphrase!")
            @NotBlank @Size(max = 72) String password,
            @Schema(description = "Роль учётной записи.", example = "EDITOR")
            @NotNull AccountRole role) {
    }

    @Schema(name = "UserResponse", description = "Публичные данные текущей учётной записи.")
    public record UserResponse(long id, String username, AccountRole role, boolean mustChangePassword) {
        private static UserResponse from(UserAccount user) {
            return new UserResponse(user.id(), user.username(), user.role(), user.mustChangePassword());
        }
    }
}
