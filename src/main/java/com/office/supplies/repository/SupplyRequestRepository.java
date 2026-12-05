package com.office.supplies.repository;

/* REST flow: Контракт хранилища заявок/позиций между сервисом и БД; REST-конфигурация подставляет Hibernate-реализацию. */

import com.office.supplies.model.RequestFilter;
import com.office.supplies.model.RequestStatus;
import com.office.supplies.model.RequestSummary;
import com.office.supplies.model.SupplyItem;
import com.office.supplies.model.SupplyRequest;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface SupplyRequestRepository {

    /**
     * Сохраняет заявку и все её позиции в одной транзакции.
     */
    SupplyRequest create(SupplyRequest request);

    Optional<SupplyRequest> findById(long id);

    List<RequestSummary> findAll(RequestFilter filter);

    boolean updateRequest(long id, LocalDate requestDate, String comment);

    SupplyItem addItem(long requestId, SupplyItem item);

    Optional<SupplyItem> findItemById(long itemId);

    boolean updateItem(SupplyItem item);

    boolean deleteItem(long itemId);

    boolean updateStatus(long requestId, RequestStatus status);

    boolean delete(long requestId);

    long countByEmployeeId(long employeeId);

    boolean existsItemName(long requestId, String itemName, Long excludeItemId);

    long count();
}
