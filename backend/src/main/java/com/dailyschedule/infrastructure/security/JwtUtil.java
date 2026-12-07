package com.dailyschedule.infrastructure.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Date;
import java.util.Optional;

/**
 * JWT 签发与校验。
 *
 * <p>access token：短有效期（默认 15min），claim {@code typ=access}。<br>
 * refresh token：长有效期（默认 7d），claim {@code typ=refresh}，仅供 /auth/refresh 用。</p>
 */
@Component
public class JwtUtil {

    public static final String CLAIM_TYPE = "typ";
    public static final String CLAIM_USERNAME = "username";
    public static final String TYPE_ACCESS = "access";
    public static final String TYPE_REFRESH = "refresh";

    private final SecretKey key;
    private final Duration accessTtl;
    private final Duration refreshTtl;

    public JwtUtil(@Value("${jwt.secret:daily-schedule-secret-key-must-be-at-least-256-bits-long!!}") String secret,
                   @Value("${jwt.access-ttl-seconds:900}") long accessTtlSeconds,
                   @Value("${jwt.refresh-ttl-seconds:604800}") long refreshTtlSeconds,
                   @Value("${jwt.expiration-ms:#{null}}") Long legacyExpirationMs) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        if (legacyExpirationMs != null) {
            this.accessTtl = Duration.ofMillis(legacyExpirationMs);
        } else {
            this.accessTtl = Duration.ofSeconds(accessTtlSeconds);
        }
        this.refreshTtl = Duration.ofSeconds(refreshTtlSeconds);
    }

    public String generateAccessToken(Long userId, String username) {
        return build(userId, username, TYPE_ACCESS, accessTtl);
    }

    public String generateRefreshToken(Long userId, String username) {
        return build(userId, username, TYPE_REFRESH, refreshTtl);
    }

    public long getAccessTtlSeconds() {
        return accessTtl.toSeconds();
    }

    /**
     * 验证并解析 token。
     *
     * @param expectedType {@link #TYPE_ACCESS} 或 {@link #TYPE_REFRESH}；传 {@code null} 不校验类型
     * @return claims 主体；非法返回 null
     */
    public Claims parse(String token, String expectedType) {
        if (token == null || token.isBlank()) return null;
        try {
            Claims claims = Jwts.parser().verifyWith(key).build()
                .parseSignedClaims(token).getPayload();
            if (expectedType != null) {
                Object typ = claims.get(CLAIM_TYPE);
                if (typ == null) typ = TYPE_ACCESS;
                if (!expectedType.equals(typ)) return null;
            }
            return claims;
        } catch (JwtException | IllegalArgumentException e) {
            return null;
        }
    }

    /** 单次解析 access token 并返回 userId。 */
    public Optional<Long> parseAccessUserId(String token) {
        return parseUserId(token, TYPE_ACCESS);
    }

    /** 单次解析 refresh token 并返回 userId（不向应用层泄漏 JJWT Claims 类型）。 */
    public Optional<Long> parseRefreshUserId(String token) {
        return parseUserId(token, TYPE_REFRESH);
    }

    public Long getUserId(String token) {
        return parseUserId(token, null).orElse(null);
    }

    public boolean validateToken(String token) {
        return parse(token, TYPE_ACCESS) != null;
    }

    private Optional<Long> parseUserId(String token, String expectedType) {
        Claims claims = parse(token, expectedType);
        if (claims == null || claims.getSubject() == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(Long.parseLong(claims.getSubject()));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    private String build(Long userId, String username, String type, Duration ttl) {
        Date now = new Date();
        return Jwts.builder()
            .subject(userId.toString())
            .claim(CLAIM_USERNAME, username)
            .claim(CLAIM_TYPE, type)
            .issuedAt(now)
            .expiration(new Date(now.getTime() + ttl.toMillis()))
            .signWith(key)
            .compact();
    }
}
