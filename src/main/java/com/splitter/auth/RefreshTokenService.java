package com.splitter.auth;

import com.splitter.common.UnauthorizedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;

/**
 * Keeps track of refresh tokens so sessions can be ended.
 * <ul>
 *   <li>Every refresh token is stored; one that is not in the table is refused.</li>
 *   <li>Rotation: using a token revokes it and returns a new one.</li>
 *   <li>Reuse detection: presenting a token that was already used (more than a few seconds ago)
 *       suggests it was copied, so every session of that user is ended.</li>
 * </ul>
 */
@Service
public class RefreshTokenService {

    /** Two tabs refreshing at nearly the same moment is normal and must not log anyone out. */
    private static final Duration REUSE_GRACE = Duration.ofSeconds(10);

    public record Rotation(Long userId, String newRefreshToken) {
    }

    private final RefreshTokenRepository tokens;
    private final JwtService jwt;

    public RefreshTokenService(RefreshTokenRepository tokens, JwtService jwt) {
        this.tokens = tokens;
        this.jwt = jwt;
    }

    @Transactional
    public String issue(Long userId) {
        JwtService.IssuedRefreshToken issued = jwt.issueRefreshToken(userId);
        tokens.save(new RefreshToken(issued.jti(), userId, issued.expiresAt()));
        return issued.token();
    }

    // The "revoke everything" step must still be saved when we then refuse the request.
    @Transactional(noRollbackFor = UnauthorizedException.class)
    public Rotation rotate(String presented) {
        JwtService.RefreshClaims claims = jwt.parseRefresh(presented).orElseThrow(RefreshTokenService::invalid);
        RefreshToken row = tokens.findForUpdate(claims.jti()).orElseThrow(RefreshTokenService::invalid);
        Instant now = Instant.now();

        if (row.getRevokedAt() != null) {
            if (row.getRevokedAt().plus(REUSE_GRACE).isBefore(now)) {
                tokens.revokeAllForUser(row.getUserId(), now);
            }
            throw invalid();
        }
        if (row.getExpiresAt().isBefore(now)) {
            throw invalid();
        }
        row.setRevokedAt(now);
        return new Rotation(row.getUserId(), issue(row.getUserId()));
    }

    /** Ends one session. Harmless if the token is unknown, expired or already revoked. */
    @Transactional
    public void revoke(String presented) {
        jwt.parseRefresh(presented)
                .flatMap(c -> tokens.findForUpdate(c.jti()))
                .filter(t -> t.getRevokedAt() == null)
                .ifPresent(t -> t.setRevokedAt(Instant.now()));
    }

    /** Ends every session of a user ("log out everywhere"). */
    @Transactional
    public int revokeAll(Long userId) {
        return tokens.revokeAllForUser(userId, Instant.now());
    }

    /** Removes rows that expired more than a day ago. */
    @Transactional
    public int deleteExpired() {
        return tokens.deleteExpiredBefore(Instant.now().minus(Duration.ofDays(1)));
    }

    private static UnauthorizedException invalid() {
        return new UnauthorizedException("Invalid or expired refresh token");
    }
}
