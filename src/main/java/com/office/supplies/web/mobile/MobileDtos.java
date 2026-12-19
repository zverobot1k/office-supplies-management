package com.office.supplies.web.mobile;

/* REST flow: DTO мобильного API КР №4: пагинация, архив, теги, заметки, массовые операции, CSV и аудит. */

import com.office.supplies.model.RequestStatus;
import com.office.supplies.web.auth.AccountRole;
import com.office.supplies.web.dto.RequestResponse;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Компактный набор DTO для Android-клиента. Вложенные record-типы
 * сериализуются Jackson так же, как и обычные классы.
 */
public final class MobileDtos {

    private MobileDtos() {
    }

    public record PageResponse<T>(
            List<T> content,
            int page,
            int size,
            long totalElements,
            int totalPages) {

        public static <T> PageResponse<T> of(List<T> content, int page, int size, long totalElements) {
            int totalPages = size <= 0 ? 0 : (int) ((totalElements + size - 1) / size);
            return new PageResponse<>(content, page, size, totalElements, totalPages);
        }
    }

    public record RequestListItem(
            long id,
            long employeeId,
            String employeeName,
            String employeeDepartment,
            LocalDate requestDate,
            RequestStatus status,
            String statusName,
            int itemCount,
            BigDecimal total,
            String comment,
            boolean archived) {
    }

    public record RequestDetails(
            RequestResponse request,
            boolean archived,
            List<String> tags,
            long noteCount) {
    }

    public record TagRequest(String tag) {
    }

    public record BulkIdsRequest(List<Long> ids) {
    }

    public record BulkStatusRequest(List<Long> ids, RequestStatus status) {
    }

    public record BulkTagRequest(List<Long> ids, String tag) {
    }

    public record BulkError(long id, String message) {
    }

    public record BulkResult(int success, int failed, List<BulkError> errors) {
    }

    public record NoteResponse(
            long id,
            long requestId,
            String author,
            String body,
            boolean pinned,
            LocalDateTime createdAt,
            LocalDateTime updatedAt) {
    }

    public record NoteRequest(String body, boolean pinned) {
    }

    public record ImportRowError(int row, String message) {
    }

    public record ImportPreviewRow(
            int row,
            String requestKey,
            LocalDate requestDate,
            String employeeEmail,
            String itemName,
            int quantity,
            BigDecimal unitPrice) {
    }

    public record ImportValidation(
            int totalRows,
            int validRows,
            int invalidRows,
            List<ImportRowError> errors,
            List<ImportPreviewRow> preview) {
    }

    public record ImportResult(int imported, int failed, List<ImportRowError> errors) {
    }

    public record StatsOverview(
            long totalRequests,
            long activeRequests,
            long archivedRequests,
            long withCommentRequests,
            BigDecimal totalAmount,
            BigDecimal averageTotal) {
    }

    public record TotalBucket(String label, long requestCount, BigDecimal totalAmount) {
    }

    public record AuditEventResponse(
            long id,
            String actor,
            String action,
            String entityType,
            Long entityId,
            String details,
            LocalDateTime createdAt) {
    }

    public record UserResponse(
            long id,
            String username,
            AccountRole role,
            boolean enabled,
            boolean mustChangePassword,
            Instant lockedUntil,
            LocalDateTime createdAt) {
    }

    public record UserUpdateRequest(AccountRole role, Boolean enabled) {
    }

    public record ResetPasswordResponse(String temporaryPassword, boolean mustChangePassword) {
    }
}
