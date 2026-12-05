package com.office.supplies.web;

/* REST flow: HTTP-граница сотрудников: принимает маршруты /api/employees, DTO и параметры; после Security/Jackson/Bean Validation вызывает общий EmployeeController, а результат переводит в response DTO. */

import com.office.supplies.controller.EmployeeController;
import com.office.supplies.model.Employee;
import com.office.supplies.model.EmployeeFilter;
import com.office.supplies.model.EmployeeSortField;
import com.office.supplies.model.SortDirection;
import com.office.supplies.web.dto.ActiveChangeRequest;
import com.office.supplies.web.dto.EmployeeRequest;
import com.office.supplies.web.dto.EmployeeResponse;
import com.office.supplies.web.mapper.ApiMapper;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

/**
 * REST-контроллер сотрудников. Это inbound-адаптер: HTTP-запрос
 * преобразуется в вызов существующего {@link EmployeeController},
 * поэтому бизнес-правила не дублируются.
 */
@RestController
@RequestMapping("/api/employees")
@Tag(name = "Сотрудники")
@SecurityRequirement(name = "bearerAuth")
public class EmployeeRestController {

    private final EmployeeController employeeController;

    public EmployeeRestController(EmployeeController employeeController) {
        this.employeeController = employeeController;
    }

    @GetMapping
    @Operation(summary = "Список сотрудников", description = "Поддерживает текстовый поиск, фильтр активности и сортировку. Доступно всем авторизованным ролям.")
    public List<EmployeeResponse> findAll(
            @Parameter(description = "Подстрока поиска по ФИО, email, отделу или должности.")
            @RequestParam(required = false) String query,
            @Parameter(description = "Оставить только активных (true) или неактивных (false).")
            @RequestParam(required = false) Boolean active,
            @Parameter(description = "Поле сортировки.")
            @RequestParam(required = false) EmployeeSortField sortBy,
            @Parameter(description = "Направление сортировки.")
            @RequestParam(required = false) SortDirection direction) {
        EmployeeFilter filter = new EmployeeFilter(query, active, sortBy, direction);
        return ApiMapper.toEmployeeResponses(employeeController.findAll(filter));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Получить сотрудника", description = "Возвращает сотрудника по идентификатору.")
    public EmployeeResponse get(@PathVariable long id) {
        return ApiMapper.toResponse(employeeController.get(id));
    }

    @PostMapping
    @Operation(summary = "Создать сотрудника", description = "Email должен быть уникальным. Требуется роль EDITOR или ADMIN.")
    public ResponseEntity<EmployeeResponse> create(@Valid @RequestBody EmployeeRequest request) {
        Employee created = employeeController.create(ApiMapper.toInput(request));
        return ResponseEntity
                .created(URI.create("/api/employees/" + created.id()))
                .body(ApiMapper.toResponse(created));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Изменить сотрудника", description = "Обновляет ФИО, email, отдел и должность.")
    public EmployeeResponse update(@PathVariable long id,
                                   @Valid @RequestBody EmployeeRequest request) {
        return ApiMapper.toResponse(employeeController.update(id, ApiMapper.toInput(request)));
    }

    @PatchMapping("/{id}/active")
    @Operation(summary = "Изменить активность", description = "Деактивированный сотрудник не может быть выбран для новой заявки.")
    public EmployeeResponse setActive(@PathVariable long id,
                                      @Valid @RequestBody ActiveChangeRequest request) {
        return ApiMapper.toResponse(employeeController.setActive(id, request.active()));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Удалить сотрудника", description = "Удаление невозможно, если у сотрудника уже есть заявки.")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        employeeController.delete(id);
    }
}
