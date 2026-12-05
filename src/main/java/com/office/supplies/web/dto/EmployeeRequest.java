package com.office.supplies.web.dto;

/* REST flow: Входной REST DTO: Jackson создаёт его из JSON, Bean Validation проверяет до метода контроллера; ApiMapper переводит дальше во внутреннюю модель. */

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Входной DTO создания/редактирования сотрудника.
 * Jakarta Bean Validation проверяет форму запроса до вызова сервиса;
 * сервис всё равно повторяет проверки — это защита от обхода API.
 */
@Schema(name = "EmployeeRequest", description = "Поля сотрудника для создания или полного обновления.")
public record EmployeeRequest(
        @Schema(description = "ФИО сотрудника.", example = "Иванова Анна Сергеевна")
        @NotBlank(message = "ФИО обязательно")
        @Size(min = 2, max = 150, message = "ФИО должно содержать от 2 до 150 символов")
        String fullName,

        @Schema(description = "Уникальный email.", example = "a.ivanova@office.ru")
        @NotBlank(message = "Email обязателен")
        @Email(message = "Некорректный email")
        @Size(max = 200, message = "Email не должен превышать 200 символов")
        String email,

        @Schema(description = "Подразделение.", example = "Административный отдел")
        @NotBlank(message = "Отдел обязателен")
        @Size(min = 2, max = 100, message = "Отдел должен содержать от 2 до 100 символов")
        String department,

        @Schema(description = "Должность сотрудника.", example = "Офис-менеджер")
        @NotBlank(message = "Должность обязательна")
        @Size(min = 2, max = 100, message = "Должность должна содержать от 2 до 100 символов")
        String position
) {
}
