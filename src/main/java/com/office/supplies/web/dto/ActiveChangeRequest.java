package com.office.supplies.web.dto;

/* REST flow: Входной REST DTO: Jackson создаёт его из JSON, Bean Validation проверяет до метода контроллера; ApiMapper переводит дальше во внутреннюю модель. */

import jakarta.validation.constraints.NotNull;

public record ActiveChangeRequest(
        @NotNull(message = "Поле active обязательно")
        Boolean active
) {
}
