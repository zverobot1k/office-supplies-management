package com.office.supplies.repository;

/* REST flow: Контракт хранилища сотрудников между сервисом и БД; REST-конфигурация подставляет HibernateEmployeeRepository, JDBC-вариант используется другими режимами. */

import com.office.supplies.model.Employee;
import com.office.supplies.model.EmployeeFilter;

import java.util.List;
import java.util.Optional;

public interface EmployeeRepository {

    Employee create(Employee employee);

    boolean update(Employee employee);

    Optional<Employee> findById(long id);

    Optional<Employee> findByEmail(String email);

    List<Employee> findAll(EmployeeFilter filter);

    boolean existsByEmail(String email, Long excludeEmployeeId);

    boolean setActive(long id, boolean active);

    boolean deleteById(long id);

    long count();

    long countActive();
}
