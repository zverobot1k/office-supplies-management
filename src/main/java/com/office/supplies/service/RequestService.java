package com.office.supplies.service;

/* REST flow: Бизнес-слой заявок: после RequestController проверяет сотрудника, позиции и правила статусов, затем вызывает SupplyRequestRepository. */

import com.office.supplies.exception.BusinessException;
import com.office.supplies.exception.EntityNotFoundException;
import com.office.supplies.exception.ValidationException;
import com.office.supplies.model.Employee;
import com.office.supplies.model.RequestFilter;
import com.office.supplies.model.RequestInput;
import com.office.supplies.model.RequestStatus;
import com.office.supplies.model.RequestSummary;
import com.office.supplies.model.SupplyItem;
import com.office.supplies.model.SupplyItemInput;
import com.office.supplies.model.SupplyRequest;
import com.office.supplies.repository.EmployeeRepository;
import com.office.supplies.repository.SupplyRequestRepository;
import com.office.supplies.util.Validators;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class RequestService {

    private static final int MAX_ITEMS = 100;
    private static final int MAX_ITEM_NAME_LENGTH = 200;
    private static final int MAX_CATEGORY_LENGTH = 100;
    private static final int MAX_UNIT_LENGTH = 20;
    private static final int MAX_COMMENT_LENGTH = 1000;
    private static final int MAX_QUANTITY = 100_000;
    private static final BigDecimal MAX_PRICE = new BigDecimal("9999999.99");

    private final EmployeeRepository employeeRepository;
    private final SupplyRequestRepository requestRepository;

    public RequestService(EmployeeRepository employeeRepository,
                          SupplyRequestRepository requestRepository) {
        this.employeeRepository = employeeRepository;
        this.requestRepository = requestRepository;
    }

    public SupplyRequest create(RequestInput input) {
        Employee employee = employeeRepository.findById(input.employeeId())
                .orElseThrow(() -> new EntityNotFoundException(
                        "Сотрудник с ID " + input.employeeId() + " не найден."));
        if (!employee.active()) {
            throw new BusinessException("Нельзя создать заявку для неактивного сотрудника.");
        }
        if (input.items().isEmpty()) {
            throw new ValidationException("Заявка должна содержать хотя бы одну позицию.");
        }
        if (input.items().size() > MAX_ITEMS) {
            throw new ValidationException("В одной заявке может быть не более " + MAX_ITEMS + " позиций.");
        }

        LocalDate requestDate = input.requestDate() == null ? LocalDate.now() : input.requestDate();
        String comment = Validators.optionalText(input.comment(), "Комментарий", MAX_COMMENT_LENGTH);

        List<SupplyItem> items = new ArrayList<>();
        Set<String> uniqueNames = new HashSet<>();
        for (SupplyItemInput itemInput : input.items()) {
            SupplyItem item = buildItem(0, itemInput);
            String nameKey = Validators.key(item.name());
            if (!uniqueNames.add(nameKey)) {
                throw new BusinessException("Позиция «" + item.name()
                        + "» указана в заявке более одного раза.");
            }
            items.add(item);
        }

        SupplyRequest request = new SupplyRequest(0, employee.id(), employee.fullName(),
                employee.department(), requestDate, RequestStatus.NEW, comment, null, null, items);
        return requestRepository.create(request);
    }

    public SupplyRequest get(long id) {
        return requestRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Заявка с ID " + id + " не найдена."));
    }

    public List<RequestSummary> findAll(RequestFilter filter) {
        return requestRepository.findAll(filter);
    }

    public void updateHeader(long requestId, LocalDate requestDate, String comment) {
        SupplyRequest request = get(requestId);
        requireEditable(request);
        if (requestDate == null) {
            throw new ValidationException("Дата заявки обязательна.");
        }
        String normalizedComment = Validators.optionalText(comment, "Комментарий", MAX_COMMENT_LENGTH);
        if (!requestRepository.updateRequest(requestId, requestDate, normalizedComment)) {
            throw new EntityNotFoundException("Заявка с ID " + requestId + " не найдена.");
        }
    }

    public SupplyItem addItem(long requestId, SupplyItemInput input) {
        SupplyRequest request = get(requestId);
        requireEditable(request);
        if (request.items().size() >= MAX_ITEMS) {
            throw new BusinessException("В одной заявке может быть не более " + MAX_ITEMS + " позиций.");
        }
        SupplyItem item = buildItem(requestId, input);
        ensureUniqueItemName(requestId, item.name(), null);
        return requestRepository.addItem(requestId, item);
    }

    public void updateItem(long requestId, long itemId, SupplyItemInput input) {
        SupplyRequest request = get(requestId);
        requireEditable(request);
        SupplyItem existingItem = findItemOfRequest(request, itemId);
        SupplyItem updated = buildItem(requestId, input);
        updated = new SupplyItem(existingItem.id(), requestId, updated.name(), updated.category(),
                updated.quantity(), updated.unit(), updated.unitPrice(), existingItem.createdAt());
        ensureUniqueItemName(requestId, updated.name(), itemId);
        if (!requestRepository.updateItem(updated)) {
            throw new EntityNotFoundException("Позиция с ID " + itemId + " не найдена.");
        }
    }

    public void deleteItem(long requestId, long itemId) {
        SupplyRequest request = get(requestId);
        requireEditable(request);
        findItemOfRequest(request, itemId);
        if (request.items().size() <= 1) {
            throw new BusinessException("Нельзя удалить последнюю позицию заявки.");
        }
        if (!requestRepository.deleteItem(itemId)) {
            throw new EntityNotFoundException("Позиция с ID " + itemId + " не найдена.");
        }
    }

    public SupplyRequest changeStatus(long requestId, RequestStatus targetStatus) {
        SupplyRequest request = get(requestId);
        if (targetStatus == null) {
            throw new ValidationException("Новый статус не указан.");
        }
        if (request.status() == targetStatus) {
            throw new BusinessException("Заявка уже находится в статусе «"
                    + targetStatus.displayName() + "».");
        }
        if (!request.status().canTransitionTo(targetStatus)) {
            throw new BusinessException("Недопустимый переход: «" + request.status().displayName()
                    + "» → «" + targetStatus.displayName() + "». Доступно: "
                    + request.status().allowedTransitionsText() + ".");
        }
        if (targetStatus == RequestStatus.APPROVED && request.total().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Нельзя согласовать заявку с нулевой стоимостью.");
        }
        if (!requestRepository.updateStatus(requestId, targetStatus)) {
            throw new EntityNotFoundException("Заявка с ID " + requestId + " не найдена.");
        }
        return get(requestId);
    }

    public void delete(long requestId) {
        SupplyRequest request = get(requestId);
        if (!request.status().isDeletable()) {
            throw new BusinessException("Удалить можно только новую, отклонённую или отменённую заявку. "
                    + "Текущий статус: «" + request.status().displayName() + "».");
        }
        if (!requestRepository.delete(requestId)) {
            throw new EntityNotFoundException("Заявка с ID " + requestId + " не найдена.");
        }
    }

    public long count() {
        return requestRepository.count();
    }

    private void requireEditable(SupplyRequest request) {
        if (!request.status().isEditable()) {
            throw new BusinessException("Редактировать позиции и параметры можно только в новой заявке. "
                    + "Текущий статус: «" + request.status().displayName() + "».");
        }
    }

    private SupplyItem findItemOfRequest(SupplyRequest request, long itemId) {
        return request.items().stream()
                .filter(item -> item.id() == itemId)
                .findFirst()
                .orElseThrow(() -> new EntityNotFoundException(
                        "Позиция с ID " + itemId + " не найдена в заявке №" + request.id() + "."));
    }

    private void ensureUniqueItemName(long requestId, String name, Long excludeItemId) {
        if (requestRepository.existsItemName(requestId, name, excludeItemId)) {
            throw new BusinessException("Позиция с названием «" + name + "» уже есть в этой заявке.");
        }
    }

    private static SupplyItem buildItem(long requestId, SupplyItemInput input) {
        String name = Validators.requireText(input.name(), "Наименование позиции", 1,
                MAX_ITEM_NAME_LENGTH);
        String category = Validators.requireText(input.category(), "Категория", 1,
                MAX_CATEGORY_LENGTH);
        String unit = Validators.requireText(input.unit(), "Единица измерения", 1, MAX_UNIT_LENGTH);
        int quantity = Validators.requireIntInRange(input.quantity(), "Количество", 1, MAX_QUANTITY);
        BigDecimal price = Validators.requireMoney(input.unitPrice(), "Цена за единицу",
                BigDecimal.ZERO, MAX_PRICE);
        return new SupplyItem(0, requestId, name, category, quantity, unit, price, null);
    }
}
