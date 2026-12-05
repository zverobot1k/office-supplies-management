package com.office.supplies.service;

/* REST flow: Бизнес-слой сотрудников: после EmployeeController нормализует и проверяет данные, применяет правила и вызывает EmployeeRepository. */

import com.office.supplies.exception.BusinessException;
import com.office.supplies.exception.EntityNotFoundException;
import com.office.supplies.model.Employee;
import com.office.supplies.model.EmployeeFilter;
import com.office.supplies.model.EmployeeInput;
import com.office.supplies.repository.EmployeeRepository;
import com.office.supplies.repository.SupplyRequestRepository;
import com.office.supplies.util.Validators;

import java.util.List;

public final class EmployeeService {

    private final EmployeeRepository employeeRepository;
    private final SupplyRequestRepository requestRepository;

    public EmployeeService(EmployeeRepository employeeRepository,
                           SupplyRequestRepository requestRepository) {
        this.employeeRepository = employeeRepository;
        this.requestRepository = requestRepository;
    }

    public Employee create(EmployeeInput input) {
        String fullName = Validators.requireText(input.fullName(), "ФИО", 2, 150);
        String email = Validators.requireEmail(input.email());
        String department = Validators.requireText(input.department(), "Отдел", 2, 100);
        String position = Validators.requireText(input.position(), "Должность", 2, 100);

        if (employeeRepository.existsByEmail(email, null)) {
            throw new BusinessException("Сотрудник с email " + email + " уже существует.");
        }
        return employeeRepository.create(new Employee(0, fullName, email, department, position, true, null));
    }

    public Employee update(long id, EmployeeInput input) {
        Employee existing = get(id);
        String fullName = Validators.requireText(input.fullName(), "ФИО", 2, 150);
        String email = Validators.requireEmail(input.email());
        String department = Validators.requireText(input.department(), "Отдел", 2, 100);
        String position = Validators.requireText(input.position(), "Должность", 2, 100);

        if (employeeRepository.existsByEmail(email, id)) {
            throw new BusinessException("Сотрудник с email " + email + " уже существует.");
        }
        Employee updated = new Employee(existing.id(), fullName, email, department, position,
                existing.active(), existing.createdAt());
        if (!employeeRepository.update(updated)) {
            throw new EntityNotFoundException("Сотрудник с ID " + id + " не найден.");
        }
        return updated;
    }

    public Employee get(long id) {
        return employeeRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Сотрудник с ID " + id + " не найден."));
    }

    public List<Employee> findAll(EmployeeFilter filter) {
        return employeeRepository.findAll(filter);
    }

    public List<Employee> findActive() {
        return employeeRepository.findAll(EmployeeFilter.activeOnly());
    }

    public Employee setActive(long id, boolean active) {
        Employee employee = get(id);
        if (!employeeRepository.setActive(id, active)) {
            throw new EntityNotFoundException("Сотрудник с ID " + id + " не найден.");
        }
        return new Employee(employee.id(), employee.fullName(), employee.email(), employee.department(),
                employee.position(), active, employee.createdAt());
    }

    public void delete(long id) {
        get(id);
        long requestCount = requestRepository.countByEmployeeId(id);
        if (requestCount > 0) {
            throw new BusinessException("Нельзя удалить сотрудника: у него есть заявки (" + requestCount
                    + "). Деактивируйте сотрудника, чтобы сохранить историю.");
        }
        if (!employeeRepository.deleteById(id)) {
            throw new EntityNotFoundException("Сотрудник с ID " + id + " не найден.");
        }
    }

    public long count() {
        return employeeRepository.count();
    }

    public long countActive() {
        return employeeRepository.countActive();
    }
}
