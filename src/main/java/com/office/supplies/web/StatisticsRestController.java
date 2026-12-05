package com.office.supplies.web;

/* REST flow: HTTP-граница статистики: принимает запросы /api/statistics, вызывает StatisticsController и возвращает DTO-ответы через ApiMapper. */

import com.office.supplies.controller.StatisticsController;
import com.office.supplies.web.dto.CategoryStatResponse;
import com.office.supplies.web.dto.EmployeeStatResponse;
import com.office.supplies.web.dto.MonthlyStatResponse;
import com.office.supplies.web.dto.OverallStatsResponse;
import com.office.supplies.web.dto.StatusStatResponse;
import com.office.supplies.web.mapper.ApiMapper;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST-контроллер аналитики. Ограничения на limit/months проверяются
 * Bean Validation до вызова сервиса; сервис повторяет проверку.
 */
@RestController
@RequestMapping("/api/statistics")
@Validated
@Tag(name = "Статистика")
@SecurityRequirement(name = "bearerAuth")
public class StatisticsRestController {

    private final StatisticsController statisticsController;

    public StatisticsRestController(StatisticsController statisticsController) {
        this.statisticsController = statisticsController;
    }

    @GetMapping("/overall")
    @Operation(summary = "Общая сводка", description = "Количество сотрудников и заявок, позиции, общая и средняя сумма.")
    public OverallStatsResponse overall() {
        return ApiMapper.toResponse(statisticsController.overall());
    }

    @GetMapping("/statuses")
    @Operation(summary = "Сводка по статусам", description = "Количество и стоимость заявок в каждом статусе.")
    public List<StatusStatResponse> byStatus() {
        return ApiMapper.toStatusResponses(statisticsController.byStatus());
    }

    @GetMapping("/categories")
    @Operation(summary = "Популярные категории", description = "Возвращает категории, отсортированные по общей стоимости позиций.")
    public List<CategoryStatResponse> topCategories(
            @Parameter(description = "Максимальное число категорий в результате.", example = "10")
            @RequestParam(defaultValue = "10")
            @Min(value = 1, message = "limit должен быть не меньше 1")
            @Max(value = 50, message = "limit должен быть не больше 50")
            int limit) {
        return ApiMapper.toCategoryResponses(statisticsController.topCategories(limit));
    }

    @GetMapping("/employees")
    @Operation(summary = "Рейтинг сотрудников", description = "Сотрудники с наибольшим объёмом заявок.")
    public List<EmployeeStatResponse> topEmployees(
            @Parameter(description = "Максимальное число сотрудников в результате.", example = "10")
            @RequestParam(defaultValue = "10")
            @Min(value = 1, message = "limit должен быть не меньше 1")
            @Max(value = 50, message = "limit должен быть не больше 50")
            int limit) {
        return ApiMapper.toEmployeeStatResponses(statisticsController.topEmployees(limit));
    }

    @GetMapping("/monthly")
    @Operation(summary = "Динамика по месяцам", description = "Количество и сумма заявок по месяцам.")
    public List<MonthlyStatResponse> monthly(
            @Parameter(description = "Число последних месяцев, от 1 до 60.", example = "12")
            @RequestParam(defaultValue = "12")
            @Min(value = 1, message = "months должен быть не меньше 1")
            @Max(value = 60, message = "months должен быть не больше 60")
            int months) {
        return ApiMapper.toMonthlyResponses(statisticsController.monthly(months));
    }
}
