package com.office.supplies.repository.hibernate;

/* REST flow: Реализация SupplyRequestRepository для REST: переводит заявки/позиции между доменными моделями и Hibernate Entity, выполняет запросы БД. */

import com.office.supplies.exception.DataAccessException;
import com.office.supplies.model.RequestFilter;
import com.office.supplies.model.RequestSortField;
import com.office.supplies.model.RequestStatus;
import com.office.supplies.model.RequestSummary;
import com.office.supplies.model.SortDirection;
import com.office.supplies.model.SupplyItem;
import com.office.supplies.model.SupplyRequest;
import com.office.supplies.repository.SupplyRequestRepository;
import com.office.supplies.repository.hibernate.entity.HibernateEmployeeEntity;
import com.office.supplies.repository.hibernate.entity.HibernateSupplyItemEntity;
import com.office.supplies.repository.hibernate.entity.HibernateSupplyRequestEntity;
import com.office.supplies.util.Validators;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.query.NativeQuery;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class HibernateSupplyRequestRepository extends HibernateRepositorySupport
        implements SupplyRequestRepository {

    public HibernateSupplyRequestRepository(SessionFactory sessionFactory) {
        super(sessionFactory);
    }

    @Override
    public SupplyRequest create(SupplyRequest request) {
        return write("сохранении заявки", session -> {
            HibernateEmployeeEntity employee =
                    session.find(HibernateEmployeeEntity.class, request.employeeId());
            if (employee == null) {
                throw new DataAccessException("Сотрудник с ID " + request.employeeId()
                        + " не найден при сохранении заявки.", null);
            }
            HibernateSupplyRequestEntity entity = new HibernateSupplyRequestEntity(employee,
                    request.requestDate(), request.status(), request.comment());
            for (SupplyItem item : request.items()) {
                entity.addItem(toEntity(item));
            }
            session.persist(entity);
            session.flush();
            session.refresh(entity);
            entity.getItems().forEach(session::refresh);
            return HibernateModelMapper.toModel(entity);
        });
    }

    @Override
    public Optional<SupplyRequest> findById(long id) {
        return read("загрузке заявки", session ->
                session.createQuery("""
                                select distinct r
                                from HibernateSupplyRequestEntity r
                                join fetch r.employee
                                left join fetch r.items
                                where r.id = :id
                                """, HibernateSupplyRequestEntity.class)
                        .setParameter("id", id)
                        .uniqueResultOptional()
                        .map(HibernateModelMapper::toModel));
    }

    @Override
    public List<RequestSummary> findAll(RequestFilter filter) {
        return read("поиске заявок", session -> findAll(session, filter));
    }

    @Override
    public boolean updateRequest(long id, LocalDate requestDate, String comment) {
        return write("обновлении заявки", session ->
                session.createNativeQuery("""
                                UPDATE supply_requests
                                SET request_date = :requestDate, comment = :comment,
                                    updated_at = CURRENT_TIMESTAMP
                                WHERE id = :id
                                """)
                        .setParameter("requestDate", requestDate)
                        .setParameter("comment", comment)
                        .setParameter("id", id)
                        .executeUpdate() > 0);
    }

    @Override
    public SupplyItem addItem(long requestId, SupplyItem item) {
        return write("добавлении позиции заявки", session -> {
            HibernateSupplyRequestEntity request =
                    session.find(HibernateSupplyRequestEntity.class, requestId);
            if (request == null) {
                throw new DataAccessException("Заявка с ID " + requestId
                        + " не найдена при добавлении позиции.", null);
            }
            HibernateSupplyItemEntity entity = toEntity(item);
            request.addItem(entity);
            session.persist(entity);
            session.flush();
            session.refresh(entity);
            return HibernateModelMapper.toModel(entity);
        });
    }

    @Override
    public Optional<SupplyItem> findItemById(long itemId) {
        return read("поиске позиции заявки", session ->
                Optional.ofNullable(session.find(HibernateSupplyItemEntity.class, itemId))
                        .map(HibernateModelMapper::toModel));
    }

    @Override
    public boolean updateItem(SupplyItem item) {
        return write("обновлении позиции заявки", session -> {
            HibernateSupplyItemEntity entity =
                    session.find(HibernateSupplyItemEntity.class, item.id());
            if (entity == null) {
                return false;
            }
            entity.setName(item.name());
            entity.setCategory(item.category());
            entity.setQuantity(item.quantity());
            entity.setUnit(item.unit());
            entity.setUnitPrice(item.unitPrice());
            return true;
        });
    }

    @Override
    public boolean deleteItem(long itemId) {
        return write("удалении позиции заявки", session -> {
            HibernateSupplyItemEntity entity =
                    session.find(HibernateSupplyItemEntity.class, itemId);
            if (entity == null) {
                return false;
            }
            session.remove(entity);
            return true;
        });
    }

    @Override
    public boolean updateStatus(long requestId, RequestStatus status) {
        return write("изменении статуса заявки", session ->
                session.createNativeQuery("""
                                UPDATE supply_requests
                                SET status = :status, updated_at = CURRENT_TIMESTAMP
                                WHERE id = :id
                                """)
                        .setParameter("status", status.name())
                        .setParameter("id", requestId)
                        .executeUpdate() > 0);
    }

    @Override
    public boolean delete(long requestId) {
        return write("удалении заявки", session -> {
            HibernateSupplyRequestEntity entity =
                    session.find(HibernateSupplyRequestEntity.class, requestId);
            if (entity == null) {
                return false;
            }
            session.remove(entity);
            return true;
        });
    }

    @Override
    public long countByEmployeeId(long employeeId) {
        return read("подсчёте заявок сотрудника", session ->
                session.createQuery("""
                                select count(r.id) from HibernateSupplyRequestEntity r
                                where r.employee.id = :employeeId
                                """, Long.class)
                        .setParameter("employeeId", employeeId)
                        .uniqueResult());
    }

    @Override
    public boolean existsItemName(long requestId, String itemName, Long excludeItemId) {
        return read("проверке названия позиции", session -> {
            String hql = excludeItemId == null
                    ? """
                      select count(i.id) from HibernateSupplyItemEntity i
                      where i.request.id = :requestId and lower(i.name) = lower(:name)
                      """
                    : """
                      select count(i.id) from HibernateSupplyItemEntity i
                      where i.request.id = :requestId and lower(i.name) = lower(:name)
                        and i.id <> :excludeItemId
                      """;
            var query = session.createQuery(hql, Long.class)
                    .setParameter("requestId", requestId)
                    .setParameter("name", itemName);
            if (excludeItemId != null) {
                query.setParameter("excludeItemId", excludeItemId);
            }
            return query.uniqueResult() > 0;
        });
    }

    @Override
    public long count() {
        return read("подсчёте заявок", session ->
                session.createQuery(
                                "select count(r.id) from HibernateSupplyRequestEntity r", Long.class)
                        .uniqueResult());
    }

    private static List<RequestSummary> findAll(Session session, RequestFilter filter) {
        StringBuilder sql = new StringBuilder("""
                SELECT r.id, r.employee_id, e.full_name, e.department, r.request_date, r.status, r.comment,
                       COUNT(si.id) AS item_count,
                       COALESCE(SUM(si.quantity * si.unit_price), 0) AS total
                FROM supply_requests r
                JOIN employees e ON e.id = r.employee_id
                LEFT JOIN supply_items si ON si.request_id = r.id
                """);
        List<String> conditions = new ArrayList<>();
        List<String> having = new ArrayList<>();
        if (filter.status() != null) {
            conditions.add("r.status = :status");
        }
        if (filter.employeeId() != null) {
            conditions.add("r.employee_id = :employeeId");
        }
        if (filter.dateFrom() != null) {
            conditions.add("r.request_date >= :dateFrom");
        }
        if (filter.dateTo() != null) {
            conditions.add("r.request_date <= :dateTo");
        }
        if (filter.query() != null) {
            conditions.add("""
                    (r.comment ILIKE :pattern ESCAPE '\\'
                     OR e.full_name ILIKE :pattern ESCAPE '\\'
                     OR e.email ILIKE :pattern ESCAPE '\\'
                     OR EXISTS (
                         SELECT 1 FROM supply_items search_item
                         WHERE search_item.request_id = r.id
                           AND (search_item.name ILIKE :pattern ESCAPE '\\'
                                OR search_item.category ILIKE :pattern ESCAPE '\\')
                     ))
                    """);
        }
        if (filter.minTotal() != null) {
            having.add("COALESCE(SUM(si.quantity * si.unit_price), 0) >= :minTotal");
        }
        if (filter.maxTotal() != null) {
            having.add("COALESCE(SUM(si.quantity * si.unit_price), 0) <= :maxTotal");
        }
        if (!conditions.isEmpty()) {
            sql.append(" WHERE ").append(String.join(" AND ", conditions));
        }
        sql.append(" GROUP BY r.id, e.id");
        if (!having.isEmpty()) {
            sql.append(" HAVING ").append(String.join(" AND ", having));
        }
        sql.append(" ORDER BY ").append(sortExpression(filter.sortBy())).append(' ')
                .append(filter.direction() == SortDirection.DESC ? "DESC" : "ASC")
                .append(", r.id DESC");

        NativeQuery<Object[]> query = session.createNativeQuery(sql.toString(), Object[].class);
        if (filter.status() != null) {
            query.setParameter("status", filter.status().name());
        }
        if (filter.employeeId() != null) {
            query.setParameter("employeeId", filter.employeeId());
        }
        if (filter.dateFrom() != null) {
            query.setParameter("dateFrom", filter.dateFrom());
        }
        if (filter.dateTo() != null) {
            query.setParameter("dateTo", filter.dateTo());
        }
        if (filter.query() != null) {
            query.setParameter("pattern",
                    "%" + Validators.escapeLike(filter.query()) + "%");
        }
        if (filter.minTotal() != null) {
            query.setParameter("minTotal", filter.minTotal());
        }
        if (filter.maxTotal() != null) {
            query.setParameter("maxTotal", filter.maxTotal());
        }
        return query.getResultList().stream()
                .map(HibernateSupplyRequestRepository::toSummary)
                .toList();
    }

    private static RequestSummary toSummary(Object[] row) {
        return new RequestSummary(
                ((Number) row[0]).longValue(),
                ((Number) row[1]).longValue(),
                (String) row[2],
                (String) row[3],
                toLocalDate(row[4]),
                RequestStatus.fromDatabase((String) row[5]),
                ((Number) row[7]).intValue(),
                amount((BigDecimal) row[8]),
                (String) row[6]
        );
    }

    private static String sortExpression(RequestSortField sortField) {
        return switch (sortField) {
            case DATE -> "r.request_date";
            case TOTAL -> "COALESCE(SUM(si.quantity * si.unit_price), 0)";
            case EMPLOYEE -> "e.full_name";
            case ID -> "r.id";
            case STATUS -> """
                    CASE r.status
                        WHEN 'NEW' THEN 1
                        WHEN 'APPROVED' THEN 2
                        WHEN 'COMPLETED' THEN 3
                        WHEN 'CANCELLED' THEN 4
                        WHEN 'REJECTED' THEN 5
                        ELSE 6
                    END
                    """;
        };
    }

    private static HibernateSupplyItemEntity toEntity(SupplyItem item) {
        return new HibernateSupplyItemEntity(item.name(), item.category(), item.quantity(),
                item.unit(), item.unitPrice());
    }

    private static BigDecimal amount(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }

    private static LocalDate toLocalDate(Object value) {
        if (value instanceof LocalDate date) {
            return date;
        }
        if (value instanceof java.sql.Date date) {
            return date.toLocalDate();
        }
        throw new IllegalStateException("Неожиданный тип даты заявки: "
                + (value == null ? "null" : value.getClass().getName()));
    }
}
