package com.office.supplies.web.mobile;

/* REST flow: HTTP-граница администрирования пользователей; маршруты доступны только роли ADMIN. */

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@Tag(name = "Пользователи")
@SecurityRequirement(name = "bearerAuth")
public class UserAdminController {

    private final UserAdminService userAdminService;

    public UserAdminController(UserAdminService userAdminService) {
        this.userAdminService = userAdminService;
    }

    @GetMapping
    @Operation(summary = "Список пользователей")
    public List<MobileDtos.UserResponse> findAll(@RequestParam(required = false) String query) {
        return userAdminService.findAll(query);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Изменить роль и доступ пользователя")
    public MobileDtos.UserResponse update(@PathVariable long id,
                                          @RequestBody MobileDtos.UserUpdateRequest request) {
        return userAdminService.update(id, request);
    }

    @PatchMapping("/{id}/enabled")
    @Operation(summary = "Включить или отключить учётную запись")
    public MobileDtos.UserResponse setEnabled(@PathVariable long id,
                                              @RequestBody EnabledRequest request) {
        MobileDtos.UserResponse existing = userAdminService.findById(id);
        return userAdminService.update(id,
                new MobileDtos.UserUpdateRequest(existing.role(), request.enabled()));
    }

    @PostMapping("/{id}/reset-password")
    @Operation(summary = "Сбросить пароль на временный",
            description = "Возвращает временный пароль один раз; при следующем входе потребуется его смена.")
    public MobileDtos.ResetPasswordResponse resetPassword(@PathVariable long id) {
        return userAdminService.resetPassword(id);
    }

    public record EnabledRequest(boolean enabled) {
    }
}
