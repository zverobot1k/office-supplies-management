package com.office.supplies.service;

import com.office.supplies.exception.BusinessException;
import com.office.supplies.exception.ValidationException;
import com.office.supplies.model.Employee;
import com.office.supplies.model.EmployeeInput;
import com.office.supplies.repository.EmployeeRepository;
import com.office.supplies.repository.SupplyRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmployeeServiceTest {

    @Mock
    private EmployeeRepository employeeRepository;

    @Mock
    private SupplyRequestRepository requestRepository;

    private EmployeeService service;

    @BeforeEach
    void setUp() {
        service = new EmployeeService(employeeRepository, requestRepository);
    }

    @Test
    void createNormalizesInputBeforeSaving() {
        when(employeeRepository.existsByEmail("anna@example.ru", null)).thenReturn(false);
        when(employeeRepository.create(any(Employee.class))).thenAnswer(invocation -> {
            Employee candidate = invocation.getArgument(0);
            return new Employee(10, candidate.fullName(), candidate.email(), candidate.department(),
                    candidate.position(), true, LocalDateTime.of(2026, 1, 1, 10, 0));
        });

        Employee created = service.create(new EmployeeInput(
                "  Анна   Иванова ", " Anna@Example.RU ", " ИТ-отдел ", " Разработчик "));

        assertThat(created.id()).isEqualTo(10);
        assertThat(created.fullName()).isEqualTo("Анна Иванова");
        assertThat(created.email()).isEqualTo("anna@example.ru");
        assertThat(created.department()).isEqualTo("ИТ-отдел");
        assertThat(created.position()).isEqualTo("Разработчик");
        assertThat(created.active()).isTrue();

        ArgumentCaptor<Employee> captor = ArgumentCaptor.forClass(Employee.class);
        verify(employeeRepository).create(captor.capture());
        assertThat(captor.getValue().email()).isEqualTo("anna@example.ru");
    }

    @Test
    void rejectsDuplicateEmail() {
        when(employeeRepository.existsByEmail("anna@example.ru", null)).thenReturn(true);

        assertThatThrownBy(() -> service.create(new EmployeeInput(
                "Анна Иванова", "anna@example.ru", "ИТ-отдел", "Разработчик")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("уже существует");

        verify(employeeRepository, never()).create(any());
    }

    @Test
    void rejectsInvalidEmailBeforeRepositoryAccess() {
        assertThatThrownBy(() -> service.create(new EmployeeInput(
                "Анна Иванова", "bad-email", "ИТ-отдел", "Разработчик")))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    void updateChecksEmailUniquenessExcludingCurrentEmployee() {
        Employee existing = employee(5, true);
        when(employeeRepository.findById(5)).thenReturn(Optional.of(existing));
        when(employeeRepository.existsByEmail("new@example.ru", 5L)).thenReturn(false);
        when(employeeRepository.update(any(Employee.class))).thenReturn(true);

        Employee updated = service.update(5, new EmployeeInput(
                "Анна Петрова", "new@example.ru", "Бухгалтерия", "Бухгалтер"));

        assertThat(updated.fullName()).isEqualTo("Анна Петрова");
        assertThat(updated.active()).isTrue();
        verify(employeeRepository).existsByEmail("new@example.ru", 5L);
    }

    @Test
    void refusesToDeleteEmployeeWithRequests() {
        when(employeeRepository.findById(5)).thenReturn(Optional.of(employee(5, true)));
        when(requestRepository.countByEmployeeId(5)).thenReturn(3L);

        assertThatThrownBy(() -> service.delete(5))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("есть заявки");

        verify(employeeRepository, never()).deleteById(5);
    }

    @Test
    void deletesEmployeeWithoutRequests() {
        when(employeeRepository.findById(5)).thenReturn(Optional.of(employee(5, true)));
        when(requestRepository.countByEmployeeId(5)).thenReturn(0L);
        when(employeeRepository.deleteById(5)).thenReturn(true);

        service.delete(5);

        verify(employeeRepository).deleteById(5);
    }

    private static Employee employee(long id, boolean active) {
        return new Employee(id, "Анна Иванова", "anna@example.ru", "ИТ-отдел", "Разработчик",
                active, LocalDateTime.of(2026, 1, 1, 10, 0));
    }
}
