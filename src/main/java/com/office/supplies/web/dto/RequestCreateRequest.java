package com.office.supplies.web.dto;

/* REST flow: Входной REST DTO: Jackson создаёт его из JSON, Bean Validation проверяет до метода контроллера; ApiMapper переводит дальше во внутреннюю модель. */

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

/**
 * Входной DTO создания заявки. Дата может отсутствовать — тогда сервис
 * подставит текущую дату, как и в консольном/JavaFX-интерфейсе.
 */
@Schema(name = "RequestCreateRequest", description = "Создание заявки с сотрудником, датой, комментарием и позициями.")
public record RequestCreateRequest(
        @Schema(description = "ID активного сотрудника, для которого оформляется заявка.", example = "1")
        @NotNull(message = "ID сотрудника обязателен")
        @Positive(message = "ID сотрудника должен быть положительным")
        Long employeeId,

        @Schema(description = "Дата заявки в ISO-формате YYYY-MM-DD. Если не передана, берётся текущая дата.",
                example = "2026-11-28")
        LocalDate requestDate,

        @Schema(description = "Необязательный комментарий.", example = "Плановое пополнение канцелярии")
        @Size(max = 1000, message = "Комментарий не должен превышать 1000 символов")
        String comment,

        @Schema(description = "Одна или несколько позиций, не более 100.")
        @Valid
        @NotEmpty(message = "Заявка должна содержать хотя бы одну позицию")
        @Size(max = 100, message = "В заявке может быть не более 100 позиций")
        List<ItemRequest> items
) {
}
