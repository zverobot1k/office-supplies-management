package com.office.supplies.web;

/* REST flow: HTTP-граница административных операций: проверка доступа выполняется Security до контроллера; дальше запрос передаётся SeedController. */

import com.office.supplies.controller.SeedController;
import com.office.supplies.web.dto.SeedResponse;
import com.office.supplies.web.mapper.ApiMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Административный сценарий демонстрационного заполнения.
 * Endpoint ограничен ролью ADMIN.
 */
@RestController
@RequestMapping("/api/admin")
@Tag(name = "Администрирование")
@SecurityRequirement(name = "bearerAuth")
public class AdminRestController {

    private final SeedController seedController;

    public AdminRestController(SeedController seedController) {
        this.seedController = seedController;
    }

    @PostMapping("/seed")
    @Operation(summary = "Добавить демо-данные", description = "Заполняет демонстрационными данными только пустую базу. Доступно ADMIN.")
    public SeedResponse seed() {
        return ApiMapper.toResponse(seedController.seed());
    }
}
