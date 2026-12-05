package com.office.supplies.web;

/* REST flow: HTTP-граница заявок: принимает /api/requests и DTO; после Security/Jackson/валидации передаёт сценарии RequestController, ответы оформляет через ApiMapper. */

import com.office.supplies.controller.RequestController;
import com.office.supplies.model.RequestFilter;
import com.office.supplies.model.RequestSortField;
import com.office.supplies.model.RequestStatus;
import com.office.supplies.model.SortDirection;
import com.office.supplies.model.SupplyItem;
import com.office.supplies.model.SupplyRequest;
import com.office.supplies.web.dto.ItemRequest;
import com.office.supplies.web.dto.ItemResponse;
import com.office.supplies.web.dto.RequestCreateRequest;
import com.office.supplies.web.dto.RequestHeaderRequest;
import com.office.supplies.web.dto.RequestResponse;
import com.office.supplies.web.dto.RequestSummaryResponse;
import com.office.supplies.web.dto.StatusChangeRequest;
import com.office.supplies.web.mapper.ApiMapper;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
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

import java.math.BigDecimal;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;

/**
 * REST-контроллер заявок и их позиций.
 */
@RestController
@RequestMapping("/api/requests")
@Tag(name = "Заявки")
@SecurityRequirement(name = "bearerAuth")
public class RequestRestController {

    private final RequestController requestController;

    public RequestRestController(RequestController requestController) {
        this.requestController = requestController;
    }

    @GetMapping
    @Operation(summary = "Список заявок", description = "Фильтрует заявки по тексту, статусу, сотруднику, дате и сумме; поддерживает сортировку.")
    public List<RequestSummaryResponse> findAll(
            @Parameter(description = "Подстрока поиска по имени сотрудника или комментарию.")
            @RequestParam(required = false) String query,
            @Parameter(description = "Точный статус заявки.")
            @RequestParam(required = false) RequestStatus status,
            @Parameter(description = "Идентификатор сотрудника.")
            @RequestParam(required = false) Long employeeId,
            @Parameter(description = "Начальная дата диапазона включительно (YYYY-MM-DD).")
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @Parameter(description = "Конечная дата диапазона включительно (YYYY-MM-DD).")
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @Parameter(description = "Минимальная сумма заявки.")
            @RequestParam(required = false) BigDecimal minTotal,
            @Parameter(description = "Максимальная сумма заявки.")
            @RequestParam(required = false) BigDecimal maxTotal,
            @Parameter(description = "Поле сортировки.")
            @RequestParam(required = false) RequestSortField sortBy,
            @Parameter(description = "Направление сортировки.")
            @RequestParam(required = false) SortDirection direction) {
        RequestFilter filter = new RequestFilter(query, status, employeeId, dateFrom, dateTo,
                minTotal, maxTotal, sortBy, direction);
        return ApiMapper.toSummaryResponses(requestController.findAll(filter));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Получить заявку", description = "Возвращает заявку с позициями и допустимыми переходами статуса.")
    public RequestResponse get(@PathVariable long id) {
        return ApiMapper.toResponse(requestController.get(id));
    }

    @PostMapping
    @Operation(summary = "Создать заявку", description = "Создаёт новую заявку для активного сотрудника; необходима хотя бы одна позиция.")
    public ResponseEntity<RequestResponse> create(@Valid @RequestBody RequestCreateRequest request) {
        SupplyRequest created = requestController.create(ApiMapper.toInput(request));
        return ResponseEntity
                .created(URI.create("/api/requests/" + created.id()))
                .body(ApiMapper.toResponse(created));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Изменить дату и комментарий", description = "Доступно только для заявки в статусе NEW.")
    public RequestResponse updateHeader(@PathVariable long id,
                                        @Valid @RequestBody RequestHeaderRequest request) {
        requestController.updateHeader(id, request.requestDate(), request.comment());
        return ApiMapper.toResponse(requestController.get(id));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Изменить статус", description = "Выполняет только разрешённый бизнес-правилами переход статуса.")
    public RequestResponse changeStatus(@PathVariable long id,
                                        @Valid @RequestBody StatusChangeRequest request) {
        return ApiMapper.toResponse(requestController.changeStatus(id, request.status()));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Удалить заявку", description = "Удаление разрешено только для NEW, REJECTED и CANCELLED.")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        requestController.delete(id);
    }

    @PostMapping("/{id}/items")
    @Operation(summary = "Добавить позицию", description = "Добавляет уникальную позицию к заявке в статусе NEW.")
    public ResponseEntity<ItemResponse> addItem(@PathVariable long id,
                                                @Valid @RequestBody ItemRequest request) {
        SupplyItem item = requestController.addItem(id, ApiMapper.toInput(request));
        return ResponseEntity
                .created(URI.create("/api/requests/" + id + "/items/" + item.id()))
                .body(ApiMapper.toResponse(item));
    }

    @PutMapping("/{id}/items/{itemId}")
    @Operation(summary = "Изменить позицию", description = "Редактирование позиций доступно только для заявки в статусе NEW.")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateItem(@PathVariable long id,
                           @PathVariable long itemId,
                           @Valid @RequestBody ItemRequest request) {
        requestController.updateItem(id, itemId, ApiMapper.toInput(request));
    }

    @DeleteMapping("/{id}/items/{itemId}")
    @Operation(summary = "Удалить позицию", description = "Нельзя удалить последнюю позицию заявки.")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteItem(@PathVariable long id, @PathVariable long itemId) {
        requestController.deleteItem(id, itemId);
    }
}
