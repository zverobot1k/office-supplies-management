package com.office.supplies.web;

/* REST flow: HTTP-граница экспорта: принимает параметры /api/export, вызывает ExportController и возвращает подготовленный файл клиенту. */

import com.office.supplies.controller.ExportController;
import com.office.supplies.model.RequestFilter;
import com.office.supplies.model.RequestSortField;
import com.office.supplies.model.RequestStatus;
import com.office.supplies.model.SortDirection;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;

/**
 * Скачивание Excel-выгрузки текущей выборки заявок.
 */
@RestController
@RequestMapping("/api/export")
@Tag(name = "Экспорт")
@SecurityRequirement(name = "bearerAuth")
public class ExportRestController {

    private static final MediaType XLSX =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final ExportController exportController;

    public ExportRestController(ExportController exportController) {
        this.exportController = exportController;
    }

    @GetMapping("/requests.xlsx")
    @Operation(summary = "Экспортировать заявки в Excel", description = "Скачивает XLSX-файл с заявками и позициями с учётом фильтров.")
    public ResponseEntity<Resource> exportRequests(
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
        Path file = exportController.exportRequests(filter);
        String fileName = file.getFileName().toString();
        return ResponseEntity.ok()
                .contentType(XLSX)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(fileName, StandardCharsets.UTF_8)
                                .build()
                                .toString())
                .body(new FileSystemResource(file));
    }
}
