package com.office.supplies.service;

import com.office.supplies.exception.BusinessException;
import com.office.supplies.exception.ValidationException;
import com.office.supplies.model.Employee;
import com.office.supplies.model.RequestInput;
import com.office.supplies.model.RequestStatus;
import com.office.supplies.model.SupplyItem;
import com.office.supplies.model.SupplyItemInput;
import com.office.supplies.model.SupplyRequest;
import com.office.supplies.repository.EmployeeRepository;
import com.office.supplies.repository.SupplyRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RequestServiceTest {

    private static final long EMPLOYEE_ID = 7L;

    @Mock
    private EmployeeRepository employeeRepository;

    @Mock
    private SupplyRequestRepository requestRepository;

    private RequestService service;

    @BeforeEach
    void setUp() {
        service = new RequestService(employeeRepository, requestRepository);
    }

    @Test
    void rejectsRequestForInactiveEmployee() {
        when(employeeRepository.findById(EMPLOYEE_ID)).thenReturn(Optional.of(employee(false)));

        assertThatThrownBy(() -> service.create(input(List.of(itemInput("Бумага", 1)))))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("неактивного");
    }

    @Test
    void rejectsRequestWithoutItems() {
        when(employeeRepository.findById(EMPLOYEE_ID)).thenReturn(Optional.of(employee(true)));

        assertThatThrownBy(() -> service.create(input(List.of())))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("хотя бы одну");
    }

    @Test
    void rejectsDuplicateItemNamesIgnoringCaseAndSpaces() {
        when(employeeRepository.findById(EMPLOYEE_ID)).thenReturn(Optional.of(employee(true)));

        assertThatThrownBy(() -> service.create(input(List.of(
                itemInput("Бумага А4", 1),
                itemInput("  бумага   а4 ", 2)))))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("более одного раза");

        verify(requestRepository, never()).create(any());
    }

    @Test
    void createsNewRequestAndCalculatesTotal() {
        when(employeeRepository.findById(EMPLOYEE_ID)).thenReturn(Optional.of(employee(true)));
        when(requestRepository.create(any(SupplyRequest.class))).thenAnswer(invocation -> {
            SupplyRequest candidate = invocation.getArgument(0);
            SupplyItem saved = new SupplyItem(1, 55, "Бумага А4", "Бумага", 10, "пачка",
                    new BigDecimal("349.90"), LocalDateTime.now());
            return new SupplyRequest(55, candidate.employeeId(), candidate.employeeName(),
                    candidate.employeeDepartment(), candidate.requestDate(), candidate.status(),
                    candidate.comment(), LocalDateTime.now(), LocalDateTime.now(), List.of(saved));
        });

        SupplyRequest created = service.create(new RequestInput(EMPLOYEE_ID, LocalDate.of(2026, 11, 1),
                "  Срочно  ", List.of(new SupplyItemInput(" Бумага А4 ", " Бумага ", 10,
                " пачка ", new BigDecimal("349.90")))));

        assertThat(created.id()).isEqualTo(55);
        assertThat(created.status()).isEqualTo(RequestStatus.NEW);
        assertThat(created.total()).isEqualByComparingTo("3499.00");

        ArgumentCaptor<SupplyRequest> captor = ArgumentCaptor.forClass(SupplyRequest.class);
        verify(requestRepository).create(captor.capture());
        SupplyRequest toSave = captor.getValue();
        assertThat(toSave.comment()).isEqualTo("Срочно");
        assertThat(toSave.items()).hasSize(1);
        assertThat(toSave.items().get(0).name()).isEqualTo("Бумага А4");
        assertThat(toSave.items().get(0).unit()).isEqualTo("пачка");
    }

    @Test
    void cannotAddItemToApprovedRequest() {
        SupplyRequest approved = request(20, RequestStatus.APPROVED, List.of(item(1, "Бумага")));
        when(requestRepository.findById(20)).thenReturn(Optional.of(approved));

        assertThatThrownBy(() -> service.addItem(20, itemInput("Ручка", 1)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("только в новой заявке");
    }

    @Test
    void cannotDeleteLastItem() {
        SupplyRequest request = request(20, RequestStatus.NEW, List.of(item(1, "Бумага")));
        when(requestRepository.findById(20)).thenReturn(Optional.of(request));

        assertThatThrownBy(() -> service.deleteItem(20, 1))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("последнюю");
    }

    @Test
    void rejectsInvalidStatusTransition() {
        SupplyRequest completed = request(20, RequestStatus.COMPLETED, List.of(item(1, "Бумага")));
        when(requestRepository.findById(20)).thenReturn(Optional.of(completed));

        assertThatThrownBy(() -> service.changeStatus(20, RequestStatus.NEW))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Недопустимый переход");
    }

    @Test
    void cannotApproveRequestWithZeroTotal() {
        SupplyItem zeroPrice = new SupplyItem(1, 20, "Образец", "Прочее", 1, "шт.",
                BigDecimal.ZERO, LocalDateTime.now());
        SupplyRequest request = request(20, RequestStatus.NEW, List.of(zeroPrice));
        when(requestRepository.findById(20)).thenReturn(Optional.of(request));

        assertThatThrownBy(() -> service.changeStatus(20, RequestStatus.APPROVED))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("нулевой стоимостью");
    }

    @Test
    void approvesNewRequestAndReturnsUpdatedState() {
        SupplyRequest newRequest = request(20, RequestStatus.NEW, List.of(item(1, "Бумага")));
        SupplyRequest approved = request(20, RequestStatus.APPROVED, List.of(item(1, "Бумага")));
        when(requestRepository.findById(20))
                .thenReturn(Optional.of(newRequest))
                .thenReturn(Optional.of(approved));
        when(requestRepository.updateStatus(20, RequestStatus.APPROVED)).thenReturn(true);

        SupplyRequest result = service.changeStatus(20, RequestStatus.APPROVED);

        assertThat(result.status()).isEqualTo(RequestStatus.APPROVED);
        verify(requestRepository).updateStatus(20, RequestStatus.APPROVED);
    }

    @Test
    void cannotDeleteApprovedRequest() {
        when(requestRepository.findById(20))
                .thenReturn(Optional.of(request(20, RequestStatus.APPROVED, List.of(item(1, "Бумага")))));

        assertThatThrownBy(() -> service.delete(20))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Удалить можно только");
    }

    private static RequestInput input(List<SupplyItemInput> items) {
        return new RequestInput(EMPLOYEE_ID, LocalDate.of(2026, 11, 1), null, items);
    }

    private static SupplyItemInput itemInput(String name, int quantity) {
        return new SupplyItemInput(name, "Канцелярия", quantity, "шт.", new BigDecimal("100.00"));
    }

    private static SupplyRequest request(long id, RequestStatus status, List<SupplyItem> items) {
        return new SupplyRequest(id, EMPLOYEE_ID, "Анна Иванова", "ИТ-отдел",
                LocalDate.of(2026, 11, 1), status, null,
                LocalDateTime.of(2026, 11, 1, 10, 0), LocalDateTime.of(2026, 11, 1, 10, 0), items);
    }

    private static SupplyItem item(long id, String name) {
        return new SupplyItem(id, 20, name, "Бумага", 2, "пачка",
                new BigDecimal("100.00"), LocalDateTime.of(2026, 11, 1, 10, 0));
    }

    private static Employee employee(boolean active) {
        return new Employee(EMPLOYEE_ID, "Анна Иванова", "anna@example.ru", "ИТ-отдел",
                "Разработчик", active, LocalDateTime.of(2026, 1, 1, 10, 0));
    }
}
