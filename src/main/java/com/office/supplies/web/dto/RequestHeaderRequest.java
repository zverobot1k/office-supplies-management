package com.office.supplies.web.dto;

/* REST flow: Входной REST DTO: Jackson создаёт его из JSON, Bean Validation проверяет до метода контроллера; ApiMapper переводит дальше во внутреннюю модель. */

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record RequestHeaderRequest(
        @NotNull(message = "Дата заявки обязательна")
        LocalDate requestDate,

        @Size(max = 1000, message = "Комментарий не должен превышать 1000 символов")
        String comment
) {
}
