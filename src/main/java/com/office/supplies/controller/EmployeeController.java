package com.office.supplies.controller;

/* REST flow: Общий фасад сценариев сотрудников для REST, консоли и JavaFX: принимает внутренние модели от REST-контроллера и делегирует EmployeeService. */

import com.office.supplies.model.Employee;
import com.office.supplies.model.EmployeeFilter;
import com.office.supplies.model.EmployeeInput;
import com.office.supplies.service.EmployeeService;

import java.util.List;

/**
 * Контроллер сценариев работы с сотрудниками. Не знает о консоли,
 * поэтому может быть переиспользован другим UI.
 */
public final class EmployeeController {

    private final EmployeeService employeeService;

    public EmployeeController(EmployeeService employeeService) {
        this.employeeService = employeeService;
    }

    public List<Employee> findAll(EmployeeFilter filter) {
        return employeeService.findAll(filter);
    }

    public List<Employee> findActive() {
        return employeeService.findActive();
    }

    public Employee get(long id) {
        return employeeService.get(id);
    }

    public Employee create(EmployeeInput input) {
        return employeeService.create(input);
    }

    public Employee update(long id, EmployeeInput input) {
        return employeeService.update(id, input);
    }

    public Employee setActive(long id, boolean active) {
        return employeeService.setActive(id, active);
    }

    public void delete(long id) {
        employeeService.delete(id);
    }

    public long count() {
        return employeeService.count();
    }

    public long countActive() {
        return employeeService.countActive();
    }
}
