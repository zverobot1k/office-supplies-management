package com.office.supplies.web.dto;

/* REST flow: Входной REST DTO: Jackson создаёт его из JSON, Bean Validation проверяет до метода контроллера; ApiMapper переводит дальше во внутреннюю модель. */

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Позиция заявки во входном JSON. Ограничения совпадают с бизнес-правилами
 * сервиса; расхождение вызовет 400 на уровне API, а не 500 в глубине.
 */
@Schema(name = "ItemRequest", description = "Позиция заказа; имя должно быть уникальным внутри заявки.")
public record ItemRequest(
        @Schema(description = "Наименование товара.", example = "Бумага А4, 500 листов")
        @NotBlank(message = "Наименование позиции обязательно")
        @Size(max = 200, message = "Наименование не должно превышать 200 символов")
        String name,

        @Schema(description = "Категория товара.", example = "Бумага")
        @NotBlank(message = "Категория обязательна")
        @Size(max = 100, message = "Категория не должна превышать 100 символов")
        String category,

        @Schema(description = "Количество от 1 до 100000.", example = "20")
        @NotNull(message = "Количество обязательно")
        @Min(value = 1, message = "Количество должно быть не меньше 1")
        @Max(value = 100_000, message = "Количество должно быть не больше 100000")
        Integer quantity,

        @Schema(description = "Единица измерения.", example = "пачка")
        @NotBlank(message = "Единица измерения обязательна")
        @Size(max = 20, message = "Единица измерения не должна превышать 20 символов")
        String unit,

        @Schema(description = "Цена за единицу, неотрицательная, до двух знаков после запятой.", example = "349.90")
        @NotNull(message = "Цена обязательна")
        @DecimalMin(value = "0.00", message = "Цена не может быть отрицательной")
        @Digits(integer = 7, fraction = 2, message = "Цена должна иметь не более 7 цифр до запятой и 2 после")
        BigDecimal unitPrice
) {
}
