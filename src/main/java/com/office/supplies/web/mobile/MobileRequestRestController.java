package com.office.supplies.web.mobile;

/* REST flow: HTTP-граница мобильного API заявок: пагинация, архив, теги, заметки, массовые операции и CSV. */

import com.office.supplies.exception.ValidationException;
import com.office.supplies.model.RequestStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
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
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/requests")
@Validated
@Tag(name = "Мобильные заявки", description = "Пагинация, архив, теги, заметки, массовые операции и CSV.")
@SecurityRequirement(name = "bearerAuth")
public class MobileRequestRestController {

    private static final long MAX_CSV_BYTES = 5L * 1024 * 1024;

    private final RequestExtrasRepository extrasRepository;
    private final RequestExtrasService extrasService;
    private final RequestCsvService csvService;

    public MobileRequestRestController(RequestExtrasRepository extrasRepository,
                                       RequestExtrasService extrasService,
                                       RequestCsvService csvService) {
        this.extrasRepository = extrasRepository;
        this.extrasService = extrasService;
        this.csvService = csvService;
    }

    @GetMapping("/page")
    @Operation(summary = "Страница заявок", description = "Серверная пагинация с поиском, фильтрами, архивом и тегом.")
    public MobileDtos.PageResponse<MobileDtos.RequestListItem> page(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) RequestStatus status,
            @RequestParam(required = false) Long employeeId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @RequestParam(required = false) BigDecimal minTotal,
            @RequestParam(required = false) BigDecimal maxTotal,
            @RequestParam(required = false) Boolean archived,
            @RequestParam(required = false) String tag,
            @RequestParam(defaultValue = "DATE") String sortBy,
            @RequestParam(defaultValue = "DESC") String direction,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return extrasRepository.findPage(query, status, employeeId, dateFrom, dateTo,
                minTotal, maxTotal, archived, tag, sortBy, direction, page, size);
    }

    @GetMapping("/{id}/full")
    @Operation(summary = "Заявка с расширениями", description = "Основные поля, архивный признак, теги и число заметок.")
    public MobileDtos.RequestDetails full(@PathVariable long id) {
        return extrasService.details(id);
    }

    @PostMapping("/{id}/archive")
    @Operation(summary = "Архивировать заявку")
    public MobileDtos.RequestDetails archive(@PathVariable long id) {
        extrasService.setArchived(id, true);
        return extrasService.details(id);
    }

    @PostMapping("/{id}/restore")
    @Operation(summary = "Восстановить заявку из архива")
    public MobileDtos.RequestDetails restore(@PathVariable long id) {
        extrasService.setArchived(id, false);
        return extrasService.details(id);
    }

    @DeleteMapping("/{id}/final")
    @Operation(summary = "Окончательно удалить архивную заявку",
            description = "Доступно только администратору и только для архивной записи.")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void finalDelete(@PathVariable long id) {
        extrasService.finalDelete(id);
    }

    @GetMapping("/{id}/tags")
    @Operation(summary = "Теги заявки")
    public List<String> tags(@PathVariable long id) {
        return extrasService.tags(id);
    }

    @PostMapping("/{id}/tags")
    @Operation(summary = "Добавить тег")
    public List<String> addTag(@PathVariable long id, @RequestBody MobileDtos.TagRequest request) {
        return extrasService.addTag(id, request.tag());
    }

    @DeleteMapping("/{id}/tags")
    @Operation(summary = "Удалить тег")
    public List<String> removeTag(@PathVariable long id, @RequestParam String tag) {
        return extrasService.removeTag(id, tag);
    }

    @GetMapping("/{id}/notes")
    @Operation(summary = "Заметки заявки", description = "Закреплённые заметки выводятся первыми.")
    public List<MobileDtos.NoteResponse> notes(@PathVariable long id) {
        return extrasService.notes(id);
    }

    @PostMapping("/{id}/notes")
    @Operation(summary = "Создать заметку")
    @ResponseStatus(HttpStatus.CREATED)
    public MobileDtos.NoteResponse addNote(@PathVariable long id,
                                           @RequestBody MobileDtos.NoteRequest request) {
        return extrasService.addNote(id, request.body(), request.pinned());
    }

    @PutMapping("/{id}/notes/{noteId}")
    @Operation(summary = "Изменить заметку")
    public MobileDtos.NoteResponse updateNote(@PathVariable long id, @PathVariable long noteId,
                                              @RequestBody MobileDtos.NoteRequest request) {
        return extrasService.updateNote(id, noteId, request.body(), request.pinned());
    }

    @DeleteMapping("/{id}/notes/{noteId}")
    @Operation(summary = "Удалить заметку")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteNote(@PathVariable long id, @PathVariable long noteId) {
        extrasService.deleteNote(id, noteId);
    }

    @PostMapping("/bulk/archive")
    @Operation(summary = "Массовое архивирование")
    public MobileDtos.BulkResult bulkArchive(@RequestBody MobileDtos.BulkIdsRequest request) {
        return extrasService.bulkArchive(request.ids(), true);
    }

    @PostMapping("/bulk/restore")
    @Operation(summary = "Массовое восстановление")
    public MobileDtos.BulkResult bulkRestore(@RequestBody MobileDtos.BulkIdsRequest request) {
        return extrasService.bulkArchive(request.ids(), false);
    }

    @PatchMapping("/bulk/status")
    @Operation(summary = "Массовая смена статуса")
    public MobileDtos.BulkResult bulkStatus(@RequestBody MobileDtos.BulkStatusRequest request) {
        return extrasService.bulkStatus(request.ids(), request.status());
    }

    @PostMapping("/bulk/tags/add")
    @Operation(summary = "Массово добавить тег")
    public MobileDtos.BulkResult bulkAddTag(@RequestBody MobileDtos.BulkTagRequest request) {
        return extrasService.bulkAddTag(request.ids(), request.tag());
    }

    @PostMapping("/bulk/tags/remove")
    @Operation(summary = "Массово удалить тег")
    public MobileDtos.BulkResult bulkRemoveTag(@RequestBody MobileDtos.BulkTagRequest request) {
        return extrasService.bulkRemoveTag(request.ids(), request.tag());
    }

    @GetMapping("/export.csv")
    @Operation(summary = "Экспорт CSV", description = "Выгружает выборку заявок и позиций в CSV.")
    public ResponseEntity<byte[]> exportCsv(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) RequestStatus status,
            @RequestParam(required = false) Long employeeId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @RequestParam(required = false) Boolean archived,
            @RequestParam(required = false) String tag) {
        byte[] content = csvService.exportCsv(query, status, employeeId, dateFrom, dateTo,
                archived, tag);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("requests.csv", StandardCharsets.UTF_8)
                        .build().toString())
                .body(content);
    }

    @PostMapping("/import/validate")
    @Operation(summary = "Проверить CSV перед импортом",
            description = "Возвращает количество корректных и ошибочных строк и список ошибок.")
    public MobileDtos.ImportValidation validateCsv(@RequestParam("file") MultipartFile file) {
        return csvService.validateCsv(readCsv(file));
    }

    @PostMapping("/import")
    @Operation(summary = "Импортировать CSV", description = "Выполняется только при отсутствии ошибок.")
    public MobileDtos.ImportResult importCsv(@RequestParam("file") MultipartFile file) {
        return csvService.importCsv(readCsv(file));
    }

    private static byte[] readCsv(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ValidationException("Выберите CSV-файл.");
        }
        if (file.getSize() > MAX_CSV_BYTES) {
            throw new ValidationException("CSV-файл не должен превышать 5 МБ.");
        }
        try {
            return file.getBytes();
        } catch (java.io.IOException exception) {
            throw new ValidationException("Не удалось прочитать CSV-файл.");
        }
    }
}
