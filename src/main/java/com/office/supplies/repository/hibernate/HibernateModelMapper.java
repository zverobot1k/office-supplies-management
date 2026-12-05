package com.office.supplies.repository.hibernate;

/* REST flow: Маппер границы БД: преобразует Hibernate Entity в обычные доменные модели перед возвратом из репозитория в сервис. */

import com.office.supplies.model.Employee;
import com.office.supplies.model.SupplyItem;
import com.office.supplies.model.SupplyRequest;
import com.office.supplies.repository.hibernate.entity.HibernateEmployeeEntity;
import com.office.supplies.repository.hibernate.entity.HibernateSupplyItemEntity;
import com.office.supplies.repository.hibernate.entity.HibernateSupplyRequestEntity;

import java.util.List;

final class HibernateModelMapper {

    private HibernateModelMapper() {
    }

    static Employee toModel(HibernateEmployeeEntity employee) {
        return new Employee(employee.getId(), employee.getFullName(), employee.getEmail(),
                employee.getDepartment(), employee.getPosition(), employee.isActive(),
                employee.getCreatedAt());
    }

    static SupplyItem toModel(HibernateSupplyItemEntity item) {
        return new SupplyItem(item.getId(), item.getRequestId(), item.getName(),
                item.getCategory(), item.getQuantity(), item.getUnit(), item.getUnitPrice(),
                item.getCreatedAt());
    }

    static SupplyRequest toModel(HibernateSupplyRequestEntity request) {
        HibernateEmployeeEntity employee = request.getEmployee();
        List<SupplyItem> items = request.getItems().stream()
                .map(HibernateModelMapper::toModel)
                .toList();
        return new SupplyRequest(request.getId(), employee.getId(), employee.getFullName(),
                employee.getDepartment(), request.getRequestDate(), request.getStatus(),
                request.getComment(), request.getCreatedAt(), request.getUpdatedAt(), items);
    }
}
