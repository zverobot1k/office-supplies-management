package com.office.supplies.web.auth;

/* REST flow: Создаёт и проверяет JWT для AuthService и JwtAuthenticationFilter; связывает login-ответ и Security-проверку запросов. */

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;

public class JwtService {

    private final SecretKey key;
    private final Duration accessTokenTtl;
    private final Clock clock;

    public JwtService(String encodedSecret, Duration accessTokenTtl, Clock clock) {
        try {
            byte[] secret = Base64.getDecoder().decode(encodedSecret);
            if (secret.length < 32) {
                throw new IllegalArgumentException("JWT signing key must contain at least 256 bits");
            }
            this.key = Keys.hmacShaKeyFor(secret);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException(
                    "app.auth.jwt-secret must be a Base64-encoded random key of at least 32 bytes", exception);
        }
        if (accessTokenTtl == null || accessTokenTtl.isNegative() || accessTokenTtl.isZero()
                || accessTokenTtl.compareTo(Duration.ofHours(1)) > 0) {
            throw new IllegalStateException("app.auth.access-token-ttl must be positive and no longer than one hour");
        }
        this.accessTokenTtl = accessTokenTtl;
        this.clock = clock;
    }

    public String issue(UserAccount user) {
        Instant now = clock.instant();
        return Jwts.builder()
                .subject(user.username())
                .claim("role", user.role().name())
                .claim("pwd_change", user.mustChangePassword())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(accessTokenTtl)))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    public AuthPrincipal parse(String token) {
        try {
            Claims claims = Jwts.parser().verifyWith(key).build()
                    .parseSignedClaims(token).getPayload();
            return new AuthPrincipal(
                    claims.getSubject(),
                    AccountRole.valueOf(claims.get("role", String.class)),
                    Boolean.TRUE.equals(claims.get("pwd_change", Boolean.class)));
        } catch (RuntimeException exception) {
            return null;
        }
    }

    public long expiresInSeconds() {
        return accessTokenTtl.toSeconds();
    }
}
