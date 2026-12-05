package com.office.supplies.controller;

/* REST flow: Общий фасад сценариев заявок для REST и других UI: принимает внутренние модели и делегирует RequestService. */

import com.office.supplies.model.RequestFilter;
import com.office.supplies.model.RequestInput;
import com.office.supplies.model.RequestStatus;
import com.office.supplies.model.RequestSummary;
import com.office.supplies.model.SupplyItem;
import com.office.supplies.model.SupplyItemInput;
import com.office.supplies.model.SupplyRequest;
import com.office.supplies.service.RequestService;

import java.time.LocalDate;
import java.util.List;

public final class RequestController {

    private final RequestService requestService;

    public RequestController(RequestService requestService) {
        this.requestService = requestService;
    }

    public List<RequestSummary> findAll(RequestFilter filter) {
        return requestService.findAll(filter);
    }

    public SupplyRequest get(long id) {
        return requestService.get(id);
    }

    public SupplyRequest create(RequestInput input) {
        return requestService.create(input);
    }

    public void updateHeader(long id, LocalDate date, String comment) {
        requestService.updateHeader(id, date, comment);
    }

    public SupplyItem addItem(long requestId, SupplyItemInput item) {
        return requestService.addItem(requestId, item);
    }

    public void updateItem(long requestId, long itemId, SupplyItemInput item) {
        requestService.updateItem(requestId, itemId, item);
    }

    public void deleteItem(long requestId, long itemId) {
        requestService.deleteItem(requestId, itemId);
    }

    public SupplyRequest changeStatus(long requestId, RequestStatus status) {
        return requestService.changeStatus(requestId, status);
    }

    public void delete(long requestId) {
        requestService.delete(requestId);
    }
}
