package com.office.supplies.repository.hibernate;

/* REST flow: Реализация EmployeeRepository для REST: получает доменные модели от сервиса, мапит в Employee Entity для БД и возвращает доменную модель через HibernateModelMapper. */

import com.office.supplies.model.Employee;
import com.office.supplies.model.EmployeeFilter;
import com.office.supplies.model.EmployeeSortField;
import com.office.supplies.model.SortDirection;
import com.office.supplies.repository.EmployeeRepository;
import com.office.supplies.repository.hibernate.entity.HibernateEmployeeEntity;
import com.office.supplies.util.Validators;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.hibernate.Session;
import org.hibernate.SessionFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class HibernateEmployeeRepository extends HibernateRepositorySupport
        implements EmployeeRepository {

    public HibernateEmployeeRepository(SessionFactory sessionFactory) {
        super(sessionFactory);
    }

    @Override
    public Employee create(Employee employee) {
        return write("сохранении сотрудника", session -> {
            HibernateEmployeeEntity entity = new HibernateEmployeeEntity(employee.fullName(),
                    employee.email(), employee.department(), employee.position(), employee.active());
            session.persist(entity);
            session.flush();
            session.refresh(entity);
            return HibernateModelMapper.toModel(entity);
        });
    }

    @Override
    public boolean update(Employee employee) {
        return write("обновлении сотрудника", session -> {
            HibernateEmployeeEntity entity = session.find(HibernateEmployeeEntity.class, employee.id());
            if (entity == null) {
                return false;
            }
            entity.setFullName(employee.fullName());
            entity.setEmail(employee.email());
            entity.setDepartment(employee.department());
            entity.setPosition(employee.position());
            return true;
        });
    }

    @Override
    public Optional<Employee> findById(long id) {
        return read("поиске сотрудника", session ->
                Optional.ofNullable(session.find(HibernateEmployeeEntity.class, id))
                        .map(HibernateModelMapper::toModel));
    }

    @Override
    public Optional<Employee> findByEmail(String email) {
        return read("поиске сотрудника по email", session ->
                session.createQuery("""
                                from HibernateEmployeeEntity e
                                where lower(e.email) = lower(:email)
                                """, HibernateEmployeeEntity.class)
                        .setParameter("email", email)
                        .uniqueResultOptional()
                        .map(HibernateModelMapper::toModel));
    }

    @Override
    public List<Employee> findAll(EmployeeFilter filter) {
        return read("получении списка сотрудников", session -> findAll(session, filter));
    }

    @Override
    public boolean existsByEmail(String email, Long excludeEmployeeId) {
        return read("проверке email сотрудника", session -> {
            String hql = excludeEmployeeId == null
                    ? "select count(e.id) from HibernateEmployeeEntity e where lower(e.email) = lower(:email)"
                    : """
                      select count(e.id) from HibernateEmployeeEntity e
                      where lower(e.email) = lower(:email) and e.id <> :excludeId
                      """;
            var query = session.createQuery(hql, Long.class).setParameter("email", email);
            if (excludeEmployeeId != null) {
                query.setParameter("excludeId", excludeEmployeeId);
            }
            return query.uniqueResult() > 0;
        });
    }

    @Override
    public boolean setActive(long id, boolean active) {
        return write("изменении активности сотрудника", session ->
                session.createMutationQuery("""
                                update HibernateEmployeeEntity e
                                set e.active = :active
                                where e.id = :id
                                """)
                        .setParameter("active", active)
                        .setParameter("id", id)
                        .executeUpdate() > 0);
    }

    @Override
    public boolean deleteById(long id) {
        return write("удалении сотрудника", session -> {
            HibernateEmployeeEntity entity = session.find(HibernateEmployeeEntity.class, id);
            if (entity == null) {
                return false;
            }
            session.remove(entity);
            return true;
        });
    }

    @Override
    public long count() {
        return countEmployees(null);
    }

    @Override
    public long countActive() {
        return countEmployees(true);
    }

    private long countEmployees(Boolean active) {
        return read("подсчёте сотрудников", session -> {
            if (active == null) {
                return session.createQuery(
                        "select count(e.id) from HibernateEmployeeEntity e", Long.class)
                        .uniqueResult();
            }
            return session.createQuery("""
                            select count(e.id) from HibernateEmployeeEntity e
                            where e.active = :active
                            """, Long.class)
                    .setParameter("active", active)
                    .uniqueResult();
        });
    }

    private static List<Employee> findAll(Session session, EmployeeFilter filter) {
        CriteriaBuilder builder = session.getCriteriaBuilder();
        CriteriaQuery<HibernateEmployeeEntity> criteria =
                builder.createQuery(HibernateEmployeeEntity.class);
        Root<HibernateEmployeeEntity> employee = criteria.from(HibernateEmployeeEntity.class);
        List<Predicate> predicates = new ArrayList<>();

        if (filter.query() != null) {
            String pattern = "%" + Validators.escapeLike(filter.query()).toLowerCase(Locale.ROOT) + "%";
            predicates.add(builder.or(
                    builder.like(builder.lower(employee.get("fullName")), pattern, '\\'),
                    builder.like(builder.lower(employee.get("email")), pattern, '\\'),
                    builder.like(builder.lower(employee.get("department")), pattern, '\\'),
                    builder.like(builder.lower(employee.get("position")), pattern, '\\')
            ));
        }
        if (filter.active() != null) {
            predicates.add(builder.equal(employee.get("active"), filter.active()));
        }
        criteria.where(predicates.toArray(Predicate[]::new));

        String sortProperty = switch (filter.sortBy()) {
            case FULL_NAME -> "fullName";
            case DEPARTMENT -> "department";
            case ACTIVE -> "active";
            case CREATED_AT -> "createdAt";
        };
        Order primaryOrder = filter.direction() == SortDirection.DESC
                ? builder.desc(employee.get(sortProperty))
                : builder.asc(employee.get(sortProperty));
        criteria.orderBy(primaryOrder, builder.asc(employee.get("id")));
        return session.createQuery(criteria).getResultList().stream()
                .map(HibernateModelMapper::toModel)
                .toList();
    }
}
