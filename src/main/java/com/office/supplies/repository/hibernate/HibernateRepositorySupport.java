package com.office.supplies.repository.hibernate;

/* REST flow: Общая инфраструктура Hibernate-репозиториев: открывает Session, для write управляет транзакцией/rollback и оборачивает ошибки. */

import com.office.supplies.exception.DataAccessException;
import org.hibernate.HibernateException;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;

import java.util.Objects;
import java.util.function.Function;

public abstract class HibernateRepositorySupport {

    private final SessionFactory sessionFactory;

    protected HibernateRepositorySupport(SessionFactory sessionFactory) {
        this.sessionFactory = Objects.requireNonNull(sessionFactory);
    }

    protected <T> T read(String operation, Function<Session, T> action) {
        return execute(operation, false, action);
    }

    protected <T> T write(String operation, Function<Session, T> action) {
        return execute(operation, true, action);
    }

    private <T> T execute(String operation, boolean transactional, Function<Session, T> action) {
        try (Session session = sessionFactory.openSession()) {
            Transaction transaction = transactional ? session.beginTransaction() : null;
            try {
                T result = action.apply(session);
                if (transaction != null) {
                    transaction.commit();
                }
                return result;
            } catch (RuntimeException exception) {
                if (transaction != null && transaction.isActive()) {
                    try {
                        transaction.rollback();
                    } catch (HibernateException rollbackException) {
                        exception.addSuppressed(rollbackException);
                    }
                }
                if (exception instanceof DataAccessException dataAccessException) {
                    throw dataAccessException;
                }
                throw new DataAccessException("Ошибка Hibernate при " + operation + ": "
                        + exception.getMessage(), exception);
            }
        } catch (HibernateException exception) {
            throw new DataAccessException("Ошибка Hibernate при " + operation + ": "
                    + exception.getMessage(), exception);
        }
    }
}
