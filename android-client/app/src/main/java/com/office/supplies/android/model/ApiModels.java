package com.office.supplies.android.model;

import java.math.BigDecimal;
import java.util.List;

/**
 * DTO REST API. Поля совпадают с JSON backend (Gson).
 * Это обычные классы (не records), чтобы Gson надёжно работал на всех Android API 26+.
 */
public final class ApiModels {

    private ApiModels() {
    }

    public static class LoginRequest {
        public String username;
        public String password;
        public String clientType;

        public LoginRequest(String username, String password) {
            this.username = username;
            this.password = password;
            this.clientType = "NATIVE";
        }
    }

    public static class RefreshRequest {
        public String refreshToken;

        public RefreshRequest(String refreshToken) {
            this.refreshToken = refreshToken;
        }
    }

    public static class TokenPair {
        public String accessToken;
        public String refreshToken;
        public long expiresIn;
    }

    public static class UserResponse {
        public long id;
        public String username;
        public String role;
        public boolean enabled;
        public boolean mustChangePassword;
    }

    public static class ChangePasswordRequest {
        public String currentPassword;
        public String newPassword;

        public ChangePasswordRequest(String currentPassword, String newPassword) {
            this.currentPassword = currentPassword;
            this.newPassword = newPassword;
        }
    }

    public static class CreateAccountRequest {
        public String username;
        public String password;
        public String role;

        public CreateAccountRequest(String username, String password, String role) {
            this.username = username;
            this.password = password;
            this.role = role;
        }
    }

    public static class PageResponse<T> {
        public List<T> content;
        public int page;
        public int size;
        public long totalElements;
        public int totalPages;
    }

    public static class RequestListItem {
        public long id;
        public long employeeId;
        public String employeeName;
        public String employeeDepartment;
        public String requestDate;
        public String status;
        public String statusName;
        public int itemCount;
        public BigDecimal total;
        public String comment;
        public boolean archived;
    }

    public static class ItemResponse {
        public long id;
        public long requestId;
        public String name;
        public String category;
        public int quantity;
        public String unit;
        public BigDecimal unitPrice;
        public BigDecimal lineTotal;
        public String createdAt;
    }

    public static class RequestResponse {
        public long id;
        public long employeeId;
        public String employeeName;
        public String employeeDepartment;
        public String requestDate;
        public String status;
        public String statusName;
        public String comment;
        public String createdAt;
        public String updatedAt;
        public BigDecimal total;
        public int itemCount;
        public boolean editable;
        public boolean deletable;
        public List<String> allowedTransitions;
        public List<ItemResponse> items;
        public Integer version;
    }

    public static class RequestDetails {
        public RequestResponse request;
        public boolean archived;
        public List<String> tags;
        public long noteCount;
    }

    public static class ItemRequest {
        public String name;
        public String category;
        public int quantity;
        public String unit;
        public BigDecimal unitPrice;

        public ItemRequest(String name, String category, int quantity, String unit, BigDecimal unitPrice) {
            this.name = name;
            this.category = category;
            this.quantity = quantity;
            this.unit = unit;
            this.unitPrice = unitPrice;
        }
    }

    public static class RequestCreateRequest {
        public long employeeId;
        public String requestDate;
        public String comment;
        public List<ItemRequest> items;

        public RequestCreateRequest(long employeeId, String requestDate, String comment, List<ItemRequest> items) {
            this.employeeId = employeeId;
            this.requestDate = requestDate;
            this.comment = comment;
            this.items = items;
        }
    }

    public static class RequestHeaderRequest {
        public String requestDate;
        public String comment;
        public Integer version;

        public RequestHeaderRequest(String requestDate, String comment, Integer version) {
            this.requestDate = requestDate;
            this.comment = comment;
            this.version = version;
        }
    }

    public static class StatusChangeRequest {
        public String status;

        public StatusChangeRequest(String status) {
            this.status = status;
        }
    }

    public static class ActiveChangeRequest {
        public boolean active;

        public ActiveChangeRequest(boolean active) {
            this.active = active;
        }
    }

    public static class EmployeeResponse {
        public long id;
        public String fullName;
        public String email;
        public String department;
        public String position;
        public boolean active;
        public String createdAt;
    }

    public static class EmployeeRequest {
        public String fullName;
        public String email;
        public String department;
        public String position;

        public EmployeeRequest(String fullName, String email, String department, String position) {
            this.fullName = fullName;
            this.email = email;
            this.department = department;
            this.position = position;
        }
    }

    public static class TagRequest {
        public String tag;

        public TagRequest(String tag) {
            this.tag = tag;
        }
    }

    public static class BulkIdsRequest {
        public List<Long> ids;

        public BulkIdsRequest(List<Long> ids) {
            this.ids = ids;
        }
    }

    public static class BulkStatusRequest {
        public List<Long> ids;
        public String status;

        public BulkStatusRequest(List<Long> ids, String status) {
            this.ids = ids;
            this.status = status;
        }
    }

    public static class BulkTagRequest {
        public List<Long> ids;
        public String tag;

        public BulkTagRequest(List<Long> ids, String tag) {
            this.ids = ids;
            this.tag = tag;
        }
    }

    public static class BulkError {
        public long id;
        public String message;
    }

    public static class BulkResult {
        public int success;
        public int failed;
        public List<BulkError> errors;
    }

    public static class NoteRequest {
        public String body;
        public boolean pinned;

        public NoteRequest(String body, boolean pinned) {
            this.body = body;
            this.pinned = pinned;
        }
    }

    public static class NoteResponse {
        public long id;
        public long requestId;
        public String author;
        public String body;
        public boolean pinned;
        public String createdAt;
        public String updatedAt;
    }

    public static class ImportRowError {
        public int row;
        public String message;
    }

    public static class ImportPreviewRow {
        public int row;
        public String requestKey;
        public String requestDate;
        public String employeeEmail;
        public String itemName;
        public int quantity;
        public BigDecimal unitPrice;
    }

    public static class ImportValidation {
        public int totalRows;
        public int validRows;
        public int invalidRows;
        public List<ImportRowError> errors;
        public List<ImportPreviewRow> preview;
    }

    public static class ImportResult {
        public int imported;
        public int failed;
        public List<ImportRowError> errors;
    }

    public static class StatsOverview {
        public long totalRequests;
        public long activeRequests;
        public long archivedRequests;
        public long withCommentRequests;
        public BigDecimal totalAmount;
        public BigDecimal averageTotal;
    }

    public static class TotalBucket {
        public String label;
        public long requestCount;
        public BigDecimal totalAmount;
    }

    public static class StatusStatResponse {
        public String status;
        public String statusName;
        public long requestCount;
        public BigDecimal totalAmount;
    }

    public static class EmployeeStatResponse {
        public long employeeId;
        public String employeeName;
        public String department;
        public long requestCount;
        public BigDecimal totalAmount;
    }

    public static class AuditEventResponse {
        public long id;
        public String actor;
        public String action;
        public String entityType;
        public Long entityId;
        public String details;
        public String createdAt;
    }

    public static class UserUpdateRequest {
        public String role;
        public Boolean enabled;

        public UserUpdateRequest(String role, Boolean enabled) {
            this.role = role;
            this.enabled = enabled;
        }
    }

    public static class EnabledRequest {
        public boolean enabled;

        public EnabledRequest(boolean enabled) {
            this.enabled = enabled;
        }
    }

    public static class ResetPasswordResponse {
        public String temporaryPassword;
        public boolean mustChangePassword;
    }

    public static class ProblemDetail {
        public String title;
        public String detail;
        public int status;
        public java.util.Map<String, String> errors;
    }
}
