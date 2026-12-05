package com.office.supplies.web.dto;

/* REST flow: Входной REST DTO: Jackson создаёт его из JSON, Bean Validation проверяет до метода контроллера; ApiMapper переводит дальше во внутреннюю модель. */

import com.office.supplies.model.RequestStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(name = "StatusChangeRequest", description = "Новый статус; фактический переход должен быть разрешён бизнес-правилами.")
public record StatusChangeRequest(
        @Schema(description = "Целевой статус заявки.", example = "APPROVED")
        @NotNull(message = "Новый статус обязателен")
        RequestStatus status
) {
}
