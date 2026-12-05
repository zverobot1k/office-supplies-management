package com.office.supplies.web.mapper;

/* REST flow: Маппер REST-границы: входные DTO превращает во внутренние input-модели перед контроллерами приложения, а доменные модели — в response DTO после сервисов. */

import com.office.supplies.model.Employee;
import com.office.supplies.model.EmployeeInput;
import com.office.supplies.model.RequestInput;
import com.office.supplies.model.RequestStatus;
import com.office.supplies.model.RequestSummary;
import com.office.supplies.model.SupplyItem;
import com.office.supplies.model.SupplyItemInput;
import com.office.supplies.model.SupplyRequest;
import com.office.supplies.model.stats.CategoryStat;
import com.office.supplies.model.stats.EmployeeStat;
import com.office.supplies.model.stats.MonthlyStat;
import com.office.supplies.model.stats.OverallStats;
import com.office.supplies.model.stats.StatusStat;
import com.office.supplies.service.SeedDataService;
import com.office.supplies.web.dto.CategoryStatResponse;
import com.office.supplies.web.dto.EmployeeRequest;
import com.office.supplies.web.dto.EmployeeResponse;
import com.office.supplies.web.dto.EmployeeStatResponse;
import com.office.supplies.web.dto.ItemRequest;
import com.office.supplies.web.dto.ItemResponse;
import com.office.supplies.web.dto.MonthlyStatResponse;
import com.office.supplies.web.dto.OverallStatsResponse;
import com.office.supplies.web.dto.RequestCreateRequest;
import com.office.supplies.web.dto.RequestResponse;
import com.office.supplies.web.dto.RequestSummaryResponse;
import com.office.supplies.web.dto.SeedResponse;
import com.office.supplies.web.dto.StatusStatResponse;

import java.util.List;

/**
 * Явное преобразование между доменными объектами и DTO API.
 *
 * <p>Домен не зависит от Jackson и HTTP; API не зависит от внутренних
 * полей домена. Это позволяет менять представление, не ломая бизнес-логику.</p>
 */
public final class ApiMapper {

    private ApiMapper() {
    }

    public static EmployeeInput toInput(EmployeeRequest request) {
        return new EmployeeInput(request.fullName(), request.email(),
                request.department(), request.position());
    }

    public static EmployeeResponse toResponse(Employee employee) {
        return new EmployeeResponse(employee.id(), employee.fullName(), employee.email(),
                employee.department(), employee.position(), employee.active(), employee.createdAt());
    }

    public static List<EmployeeResponse> toEmployeeResponses(List<Employee> employees) {
        return employees.stream().map(ApiMapper::toResponse).toList();
    }

    public static SupplyItemInput toInput(ItemRequest request) {
        return new SupplyItemInput(request.name(), request.category(), request.quantity(),
                request.unit(), request.unitPrice());
    }

    public static ItemResponse toResponse(SupplyItem item) {
        return new ItemResponse(item.id(), item.requestId(), item.name(), item.category(),
                item.quantity(), item.unit(), item.unitPrice(), item.lineTotal(), item.createdAt());
    }

    public static RequestInput toInput(RequestCreateRequest request) {
        return new RequestInput(request.employeeId(), request.requestDate(), request.comment(),
                request.items().stream().map(ApiMapper::toInput).toList());
    }

    public static RequestSummaryResponse toResponse(RequestSummary summary) {
        return new RequestSummaryResponse(summary.id(), summary.employeeId(), summary.employeeName(),
                summary.employeeDepartment(), summary.requestDate(), summary.status(),
                summary.status().displayName(), summary.itemCount(), summary.total(), summary.comment());
    }

    public static List<RequestSummaryResponse> toSummaryResponses(List<RequestSummary> summaries) {
        return summaries.stream().map(ApiMapper::toResponse).toList();
    }

    public static RequestResponse toResponse(SupplyRequest request) {
        RequestStatus status = request.status();
        return new RequestResponse(
                request.id(),
                request.employeeId(),
                request.employeeName(),
                request.employeeDepartment(),
                request.requestDate(),
                status,
                status.displayName(),
                request.comment(),
                request.createdAt(),
                request.updatedAt(),
                request.total(),
                request.itemCount(),
                status.isEditable(),
                status.isDeletable(),
                List.copyOf(status.allowedTransitions()),
                request.items().stream().map(ApiMapper::toResponse).toList()
        );
    }

    public static SeedResponse toResponse(SeedDataService.SeedResult result) {
        return new SeedResponse(result.employees(), result.requests(), result.items());
    }

    public static OverallStatsResponse toResponse(OverallStats stats) {
        return new OverallStatsResponse(stats.employeeCount(), stats.activeEmployeeCount(),
                stats.requestCount(), stats.itemCount(), stats.totalAmount(),
                stats.averageRequestAmount());
    }

    public static StatusStatResponse toResponse(StatusStat stat) {
        return new StatusStatResponse(stat.status(), stat.status().displayName(),
                stat.requestCount(), stat.totalAmount());
    }

    public static List<StatusStatResponse> toStatusResponses(List<StatusStat> stats) {
        return stats.stream().map(ApiMapper::toResponse).toList();
    }

    public static CategoryStatResponse toResponse(CategoryStat stat) {
        return new CategoryStatResponse(stat.category(), stat.itemLineCount(),
                stat.totalQuantity(), stat.totalAmount());
    }

    public static List<CategoryStatResponse> toCategoryResponses(List<CategoryStat> stats) {
        return stats.stream().map(ApiMapper::toResponse).toList();
    }

    public static EmployeeStatResponse toResponse(EmployeeStat stat) {
        return new EmployeeStatResponse(stat.employeeId(), stat.employeeName(),
                stat.department(), stat.requestCount(), stat.totalAmount());
    }

    public static List<EmployeeStatResponse> toEmployeeStatResponses(List<EmployeeStat> stats) {
        return stats.stream().map(ApiMapper::toResponse).toList();
    }

    public static MonthlyStatResponse toResponse(MonthlyStat stat) {
        return new MonthlyStatResponse(stat.month().toString(), stat.requestCount(), stat.totalAmount());
    }

    public static List<MonthlyStatResponse> toMonthlyResponses(List<MonthlyStat> stats) {
        return stats.stream().map(ApiMapper::toResponse).toList();
    }
}
