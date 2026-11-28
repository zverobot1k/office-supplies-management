package com.office.supplies.web.dto;

import jakarta.validation.constraints.NotNull;

public record ActiveChangeRequest(
        @NotNull(message = "Поле active обязательно")
        Boolean active
) {
}
