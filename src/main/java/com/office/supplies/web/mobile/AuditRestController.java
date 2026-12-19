package com.office.supplies.web.mobile;

/* REST flow: HTTP-граница журнала аудита: доступ только ADMIN, поиск и пагинация событий. */

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/audit")
@Validated
@Tag(name = "Аудит")
@SecurityRequirement(name = "bearerAuth")
public class AuditRestController {

    private final AuditService auditService;

    public AuditRestController(AuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping
    @Operation(summary = "Журнал аудита", description = "Поиск по пользователю, действию, сущности и деталям.")
    public MobileDtos.PageResponse<MobileDtos.AuditEventResponse> search(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String action,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "30") @Min(1) @Max(100) int size) {
        return auditService.search(query, action, page, size);
    }
}
