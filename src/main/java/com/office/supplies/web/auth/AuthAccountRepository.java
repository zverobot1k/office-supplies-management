package com.office.supplies.web.auth;

/* REST flow: Hibernate-доступ к учётным записям и refresh-сессиям; вызывается AuthService и хранит auth-данные отдельно от employee/request моделей. */

import com.office.supplies.exception.DataAccessException;
import com.office.supplies.repository.hibernate.HibernateRepositorySupport;
import com.office.supplies.repository.hibernate.entity.HibernateAppUserEntity;
import com.office.supplies.repository.hibernate.entity.HibernateAuthSessionEntity;
import jakarta.persistence.LockModeType;
import org.hibernate.SessionFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;

import java.sql.SQLException;
import java.time.Instant;
import java.util.Optional;

@Repository
public class AuthAccountRepository extends HibernateRepositorySupport {

    public AuthAccountRepository(SessionFactory sessionFactory) {
        super(sessionFactory);
    }

    public Optional<UserAccount> findByUsername(String username) {
        return read("поиске учётной записи по логину", session ->
                session.createQuery("""
                                from HibernateAppUserEntity u
                                where lower(u.username) = lower(:username)
                                """, HibernateAppUserEntity.class)
                        .setParameter("username", username)
                        .uniqueResultOptional()
                        .map(AuthAccountRepository::toAccount));
    }

    public Optional<UserAccount> findById(long id) {
        return read("поиске учётной записи по ID", session ->
                Optional.ofNullable(session.find(HibernateAppUserEntity.class, id))
                        .map(AuthAccountRepository::toAccount));
    }

    public UserAccount create(String username, String passwordHash, AccountRole role) {
        try {
            return write("создании учётной записи", session -> {
                HibernateAppUserEntity user = new HibernateAppUserEntity(username, passwordHash, role);
                session.persist(user);
                session.flush();
                return toAccount(user);
            });
        } catch (DataAccessException exception) {
            if (isUniqueViolation(exception)) {
                throw new DuplicateKeyException("Username is already in use.", exception);
            }
            throw exception;
        }
    }

    public Optional<UserAccount> createIfAbsent(String username, String passwordHash, AccountRole role) {
        return write("создании bootstrap-учётной записи", session -> {
            int inserted = session.createNativeMutationQuery("""
                            INSERT INTO app_users (username, password_hash, role, must_change_password)
                            VALUES (:username, :passwordHash, :role, TRUE)
                            ON CONFLICT DO NOTHING
                            """)
                    .setParameter("username", username)
                    .setParameter("passwordHash", passwordHash)
                    .setParameter("role", role.name())
                    .executeUpdate();
            if (inserted == 0) {
                return Optional.empty();
            }
            return session.createQuery("""
                            from HibernateAppUserEntity u
                            where lower(u.username) = lower(:username)
                            """, HibernateAppUserEntity.class)
                    .setParameter("username", username)
                    .uniqueResultOptional()
                    .map(AuthAccountRepository::toAccount);
        });
    }

    public void recordFailedLogin(long id) {
        write("учёте неудачной попытки входа", session ->
                session.createNativeMutationQuery("""
                                UPDATE app_users
                                SET failed_login_count =
                                        CASE WHEN failed_login_since IS NULL
                                                  OR failed_login_since < CURRENT_TIMESTAMP - INTERVAL '15 minutes'
                                             THEN 1 ELSE failed_login_count + 1 END,
                                    failed_login_since =
                                        CASE WHEN failed_login_since IS NULL
                                                  OR failed_login_since < CURRENT_TIMESTAMP - INTERVAL '15 minutes'
                                             THEN CURRENT_TIMESTAMP ELSE failed_login_since END,
                                    locked_until =
                                        CASE WHEN (CASE WHEN failed_login_since IS NULL
                                                             OR failed_login_since < CURRENT_TIMESTAMP - INTERVAL '15 minutes'
                                                        THEN 1 ELSE failed_login_count + 1 END) >= 5
                                             THEN CURRENT_TIMESTAMP + INTERVAL '15 minutes' ELSE locked_until END
                                WHERE id = :id
                                """)
                        .setParameter("id", id)
                        .executeUpdate());
    }

    public void clearFailedLogins(long id) {
        write("сбросе неудачных попыток входа", session ->
                session.createMutationQuery("""
                                update HibernateAppUserEntity u
                                set u.failedLoginCount = 0, u.failedLoginSince = null, u.lockedUntil = null
                                where u.id = :id
                                """)
                        .setParameter("id", id)
                        .executeUpdate());
    }

    public boolean updatePasswordAndRevokeSessions(long id, String passwordHash) {
        return write("смене пароля и отзыве refresh-сессий", session -> {
            int updated = session.createMutationQuery("""
                                update HibernateAppUserEntity u
                                set u.passwordHash = :passwordHash, u.mustChangePassword = false,
                                    u.failedLoginCount = 0, u.failedLoginSince = null, u.lockedUntil = null
                                where u.id = :id
                                """)
                        .setParameter("passwordHash", passwordHash)
                        .setParameter("id", id)
                        .executeUpdate();
            if (updated == 0) {
                return false;
            }
            session.createMutationQuery("""
                            update HibernateAuthSessionEntity s
                            set s.revokedAt = current_timestamp
                            where s.user.id = :userId and s.revokedAt is null
                            """)
                    .setParameter("userId", id)
                    .executeUpdate();
            return true;
        });
    }

    public void insertRefreshSession(long userId, String tokenHash, Instant expiresAt) {
        write("создании refresh-сессии", session -> {
            HibernateAppUserEntity user = session.find(HibernateAppUserEntity.class, userId);
            if (user == null) {
                throw new DataAccessException("Учётная запись для refresh-сессии не найдена.", null);
            }
            session.persist(new HibernateAuthSessionEntity(user, tokenHash, expiresAt));
            return null;
        });
    }

    public Optional<UserAccount> rotateRefreshSession(String oldTokenHash, String newTokenHash,
                                                       Instant expiresAt) {
        return write("ротации refresh-сессии", session -> {
            Optional<HibernateAuthSessionEntity> activeSession = session.createQuery("""
                                select s
                                from HibernateAuthSessionEntity s
                                join fetch s.user
                                where s.tokenHash = :tokenHash
                                  and s.revokedAt is null
                                  and s.expiresAt > current_timestamp
                                """, HibernateAuthSessionEntity.class)
                        .setParameter("tokenHash", oldTokenHash)
                        .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                        .uniqueResultOptional();
            if (activeSession.isEmpty()) {
                return Optional.empty();
            }
            HibernateAuthSessionEntity oldSession = activeSession.get();
            int revoked = session.createMutationQuery("""
                            update HibernateAuthSessionEntity s
                            set s.revokedAt = current_timestamp
                            where s.id = :id and s.revokedAt is null
                            """)
                    .setParameter("id", oldSession.getId())
                    .executeUpdate();
            if (revoked != 1) {
                return Optional.empty();
            }
            HibernateAppUserEntity user = oldSession.getUser();
            session.persist(new HibernateAuthSessionEntity(user, newTokenHash, expiresAt));
            return Optional.of(toAccount(user));
        });
    }

    public boolean revokeSession(String tokenHash) {
        return write("отзыве refresh-сессии", session ->
                session.createMutationQuery("""
                                update HibernateAuthSessionEntity s
                                set s.revokedAt = current_timestamp
                                where s.tokenHash = :tokenHash and s.revokedAt is null
                                """)
                        .setParameter("tokenHash", tokenHash)
                        .executeUpdate() == 1);
    }

    private static UserAccount toAccount(HibernateAppUserEntity user) {
        return new UserAccount(user.getId(), user.getUsername(), user.getPasswordHash(),
                user.getRole(), user.isMustChangePassword(), user.isEnabled(), user.getLockedUntil());
    }

    private static boolean isUniqueViolation(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sqlException && "23505".equals(sqlException.getSQLState())) {
                return true;
            }
        }
        return false;
    }
}
