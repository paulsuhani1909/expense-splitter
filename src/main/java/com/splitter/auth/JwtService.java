package com.splitter.auth;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

@Service
public class JwtService {

    public enum TokenType { ACCESS, REFRESH }

    private static final String TYPE_CLAIM = "type";

    private final SecretKey key;
    private final JwtProperties props;

    public JwtService(JwtProperties props) {
        if (props.secret() == null || props.secret().getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("app.jwt.secret must be at least 32 bytes");
        }
        this.props = props;
        this.key = Keys.hmacShaKeyFor(props.secret().getBytes(StandardCharsets.UTF_8));
    }

    public String accessToken(Long userId) {
        return build(userId, TokenType.ACCESS, Duration.ofMinutes(props.accessTtlMinutes()));
    }

    public record IssuedRefreshToken(String token, String jti, Instant expiresAt) {
    }

    public record RefreshClaims(Long userId, String jti) {
    }

    /** A refresh token carries a random id (jti) so the server can revoke it later. */
    public IssuedRefreshToken issueRefreshToken(Long userId) {
        Instant now = Instant.now();
        Instant expires = now.plus(Duration.ofDays(props.refreshTtlDays()));
        String jti = UUID.randomUUID().toString();
        String token = Jwts.builder()
                .id(jti)
                .subject(String.valueOf(userId))
                .claim(TYPE_CLAIM, TokenType.REFRESH.name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expires))
                .signWith(key)
                .compact();
        return new IssuedRefreshToken(token, jti, expires);
    }

    /** Checks the signature, expiry and type of a refresh token and returns who it belongs to and its id. */
    public Optional<RefreshClaims> parseRefresh(String token) {
        try {
            Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
            if (!TokenType.REFRESH.name().equals(claims.get(TYPE_CLAIM, String.class)) || claims.getId() == null) {
                return Optional.empty();
            }
            return Optional.of(new RefreshClaims(Long.valueOf(claims.getSubject()), claims.getId()));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    public long accessTtlSeconds() {
        return Duration.ofMinutes(props.accessTtlMinutes()).toSeconds();
    }

    /** Returns the user id if the token is valid, unexpired and of the expected type. */
    public Optional<Long> parse(String token, TokenType expected) {
        try {
            Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
            if (!expected.name().equals(claims.get(TYPE_CLAIM, String.class))) {
                return Optional.empty();
            }
            return Optional.of(Long.valueOf(claims.getSubject()));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private String build(Long userId, TokenType type, Duration ttl) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim(TYPE_CLAIM, type.name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(ttl)))
                .signWith(key)
                .compact();
    }
}
