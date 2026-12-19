package com.office.supplies.web.auth;

/* REST flow: Сценарии аутентификации: AuthController передаёт сюда login/refresh/password операции; сервис проверяет учётные данные и управляет токенами/сессиями. */

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class AuthService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final AuthAccountRepository accounts;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final Duration refreshTokenTtl;
    private final Clock clock;

    public AuthService(AuthAccountRepository accounts,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       AuthProperties properties,
                       Clock clock) {
        this.accounts = accounts;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.refreshTokenTtl = properties.getRefreshTokenTtl();
        this.clock = clock;
        if (refreshTokenTtl == null || refreshTokenTtl.isNegative() || refreshTokenTtl.isZero()
                || refreshTokenTtl.compareTo(Duration.ofDays(30)) > 0) {
            throw new IllegalStateException("app.auth.refresh-token-ttl must be positive and no longer than 30 days");
        }
    }

    public TokenPair login(String username, String password) {
        UserAccount user = accounts.findByUsername(username.trim()).orElse(null);
        if (user == null || !user.enabled()) {
            throw new AuthFailureException();
        }
        Instant now = clock.instant();
        if (user.lockedUntil() != null && user.lockedUntil().isAfter(now)) {
            throw new AuthFailureException();
        }
        if (!passwordEncoder.matches(password, user.passwordHash())) {
            accounts.recordFailedLogin(user.id());
            throw new AuthFailureException();
        }
        accounts.clearFailedLogins(user.id());
        return issuePair(user);
    }

    public TokenPair refresh(String refreshToken) {
        String oldHash = hashRefreshToken(refreshToken);
        byte[] random = new byte[32];
        RANDOM.nextBytes(random);
        String newRefreshToken = Base64.getUrlEncoder().withoutPadding().encodeToString(random);
        UserAccount user = accounts.rotateRefreshSession(oldHash, hashRefreshToken(newRefreshToken),
                        clock.instant().plus(refreshTokenTtl))
                .orElseThrow(AuthFailureException::new);
        return new TokenPair(jwtService.issue(user), newRefreshToken, jwtService.expiresInSeconds());
    }

    public void logout(String refreshToken) {
        if (refreshToken != null && !refreshToken.isBlank()) {
            accounts.revokeSession(hashRefreshToken(refreshToken));
        }
    }

    public UserAccount createAccount(String username, String password, AccountRole role) {
        String normalizedUsername = username.trim();
        validatePassword(password);
        try {
            return accounts.create(normalizedUsername, passwordEncoder.encode(password), role);
        } catch (DuplicateKeyException exception) {
            throw new AccountConflictException();
        }
    }

    public UserAccount createBootstrapAdmin(String username, String password) {
        validatePassword(password);
        String normalizedUsername = normalizeUsername(username);
        UserAccount user = accounts.createIfAbsent(normalizedUsername,
                        passwordEncoder.encode(password), AccountRole.ADMIN)
                .orElseGet(() -> accounts.findByUsername(normalizedUsername).orElseThrow());
        if (user.role() != AccountRole.ADMIN) {
            throw new IllegalStateException("Configured bootstrap account already exists without the ADMIN role.");
        }
        return user;
    }

    public UserAccount changePassword(String username, String currentPassword, String newPassword) {
        UserAccount user = accounts.findByUsername(username).orElseThrow(AuthFailureException::new);
        if (!passwordEncoder.matches(currentPassword, user.passwordHash())) {
            throw new AuthFailureException();
        }
        validatePassword(newPassword);
        if (passwordEncoder.matches(newPassword, user.passwordHash())) {
            throw new AuthInputException("New password must differ from the current password.");
        }
        if (!accounts.updatePasswordAndRevokeSessions(user.id(), passwordEncoder.encode(newPassword))) {
            throw new AuthFailureException();
        }
        return accounts.findById(user.id()).orElseThrow();
    }

    private TokenPair issuePair(UserAccount user) {
        byte[] random = new byte[32];
        RANDOM.nextBytes(random);
        String refreshToken = Base64.getUrlEncoder().withoutPadding().encodeToString(random);
        accounts.insertRefreshSession(user.id(), hashRefreshToken(refreshToken),
                clock.instant().plus(refreshTokenTtl));
        return new TokenPair(jwtService.issue(user), refreshToken, jwtService.expiresInSeconds());
    }

    private static String hashRefreshToken(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank() || refreshToken.length() > 200) {
            throw new AuthFailureException();
        }
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(refreshToken.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private static void validatePassword(String password) {
        if (!PasswordPolicy.isAcceptable(password)) {
            throw new AuthInputException(
                    "Password must be 12-72 UTF-8 bytes and include lowercase, uppercase, digit and symbol characters.");
        }
    }

    private static String normalizeUsername(String username) {
        if (username == null || username.isBlank() || username.trim().length() > 80) {
            throw new AuthInputException("Username must contain between 1 and 80 characters.");
        }
        return username.trim();
    }

    @Schema(name = "TokenPair", description = "Краткоживущий JWT и серверный refresh-токен.")
    public record TokenPair(
            @Schema(description = "Access JWT для заголовка Authorization: Bearer.", example = "eyJhbGciOiJIUzI1NiJ9...")
            String accessToken,
            @Schema(description = "Refresh-токен; хранится клиентом и передаётся только в refresh/logout.")
            String refreshToken,
            @Schema(description = "Срок действия access JWT в секундах.", example = "900")
            long expiresIn) {
    }
}
