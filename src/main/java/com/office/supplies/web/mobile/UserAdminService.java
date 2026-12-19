package com.office.supplies.web.mobile;

/* REST flow: Администрирование пользователей: список, смена роли, включение/отключение и сброс временного пароля. */

import com.office.supplies.exception.BusinessException;
import com.office.supplies.exception.EntityNotFoundException;
import com.office.supplies.exception.ValidationException;
import com.office.supplies.web.auth.AccountRole;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

@Service
public class UserAdminService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String SYMBOLS = "!@#$%^&*()-_=+";

    private final JdbcTemplate jdbcTemplate;
    private final PasswordEncoder passwordEncoder;

    public UserAdminService(JdbcTemplate jdbcTemplate, PasswordEncoder passwordEncoder) {
        this.jdbcTemplate = jdbcTemplate;
        this.passwordEncoder = passwordEncoder;
    }

    public List<MobileDtos.UserResponse> findAll(String query) {
        StringBuilder sql = new StringBuilder("""
                SELECT id, username, role, enabled, must_change_password, locked_until, created_at
                FROM app_users
                """);
        List<Object> params = new ArrayList<>();
        if (query != null && !query.isBlank()) {
            sql.append(" WHERE username ILIKE ? ESCAPE '\\'");
            params.add("%" + escapeLike(query.trim()) + "%");
        }
        sql.append(" ORDER BY lower(username)");
        return jdbcTemplate.query(sql.toString(), USER_MAPPER, params.toArray());
    }

    public MobileDtos.UserResponse update(long id, MobileDtos.UserUpdateRequest request) {
        if (request == null || request.role() == null) {
            throw new ValidationException("Роль пользователя обязательна.");
        }
        MobileDtos.UserResponse existing = findById(id);
        boolean newEnabled = request.enabled() == null ? existing.enabled() : request.enabled();
        String actor = SecurityUtils.currentActor();

        if (existing.username().equalsIgnoreCase(actor) && !newEnabled) {
            throw new BusinessException("Нельзя отключить собственную учётную запись.");
        }
        if (existing.role() == AccountRole.ADMIN && existing.enabled()
                && (request.role() != AccountRole.ADMIN || !newEnabled)) {
            Long remainingAdmins = jdbcTemplate.queryForObject("""
                    SELECT count(*) FROM app_users
                    WHERE role = 'ADMIN' AND enabled AND id <> ?
                    """, Long.class, id);
            if (remainingAdmins == null || remainingAdmins == 0) {
                throw new BusinessException("Нельзя оставить систему без активного администратора.");
            }
        }

        int updated = jdbcTemplate.update("""
                UPDATE app_users SET role = ?, enabled = ? WHERE id = ?
                """, request.role().name(), newEnabled, id);
        if (updated == 0) {
            throw new EntityNotFoundException("Пользователь с ID " + id + " не найден.");
        }
        if (!newEnabled) {
            revokeSessions(id);
        }
        return findById(id);
    }

    public MobileDtos.ResetPasswordResponse resetPassword(long id) {
        MobileDtos.UserResponse existing = findById(id);
        String temporaryPassword = generateTemporaryPassword();
        int updated = jdbcTemplate.update("""
                        UPDATE app_users
                        SET password_hash = ?, must_change_password = TRUE,
                            failed_login_count = 0, failed_login_since = NULL, locked_until = NULL,
                            enabled = TRUE
                        WHERE id = ?
                        """, passwordEncoder.encode(temporaryPassword), id);
        if (updated == 0) {
            throw new EntityNotFoundException("Пользователь с ID " + id + " не найден.");
        }
        revokeSessions(id);
        return new MobileDtos.ResetPasswordResponse(temporaryPassword, true);
    }

    public MobileDtos.UserResponse findById(long id) {
        List<MobileDtos.UserResponse> users = jdbcTemplate.query("""
                        SELECT id, username, role, enabled, must_change_password, locked_until, created_at
                        FROM app_users WHERE id = ?
                        """, USER_MAPPER, id);
        return users.stream().findFirst()
                .orElseThrow(() -> new EntityNotFoundException("Пользователь с ID " + id + " не найден."));
    }

    private void revokeSessions(long userId) {
        jdbcTemplate.update("""
                UPDATE auth_sessions SET revoked_at = CURRENT_TIMESTAMP
                WHERE user_id = ? AND revoked_at IS NULL
                """, userId);
    }

    private static String generateTemporaryPassword() {
        StringBuilder password = new StringBuilder(16);
        password.append(randomChar("abcdefghijkmnopqrstuvwxyz"));
        password.append(randomChar("ABCDEFGHJKLMNPQRSTUVWXYZ"));
        password.append(randomChar("23456789"));
        password.append(randomChar(SYMBOLS));
        String alphabet = "abcdefghijkmnopqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789" + SYMBOLS;
        while (password.length() < 16) {
            password.append(randomChar(alphabet));
        }
        List<Character> characters = new ArrayList<>();
        for (char character : password.toString().toCharArray()) {
            characters.add(character);
        }
        java.util.Collections.shuffle(characters, RANDOM);
        StringBuilder shuffled = new StringBuilder(characters.size());
        characters.forEach(shuffled::append);
        return shuffled.toString();
    }

    private static char randomChar(String alphabet) {
        return alphabet.charAt(RANDOM.nextInt(alphabet.length()));
    }

    private static final RowMapper<MobileDtos.UserResponse> USER_MAPPER =
            (rs, rowNum) -> {
                Timestamp lockedUntil = rs.getTimestamp("locked_until");
                return new MobileDtos.UserResponse(
                        rs.getLong("id"),
                        rs.getString("username"),
                        AccountRole.valueOf(rs.getString("role")),
                        rs.getBoolean("enabled"),
                        rs.getBoolean("must_change_password"),
                        lockedUntil == null ? null : lockedUntil.toInstant(),
                        rs.getTimestamp("created_at").toLocalDateTime());
            };

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
