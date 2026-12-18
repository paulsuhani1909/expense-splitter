package com.splitter.auth;

import com.splitter.auth.AuthDtos.AuthResponse;
import com.splitter.auth.AuthDtos.Session;
import com.splitter.auth.AuthDtos.LoginRequest;
import com.splitter.auth.AuthDtos.SignupRequest;
import com.splitter.common.ConflictException;
import com.splitter.common.TooManyRequestsException;
import com.splitter.common.UnauthorizedException;
import com.splitter.user.User;
import com.splitter.user.UserDto;
import com.splitter.user.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final LoginAttemptLimiter limiter;
    private final RefreshTokenService refreshTokens;

    public AuthService(UserRepository users, PasswordEncoder encoder, JwtService jwt, LoginAttemptLimiter limiter,
                       RefreshTokenService refreshTokens) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
        this.limiter = limiter;
        this.refreshTokens = refreshTokens;
    }

    @Transactional
    public Session signup(SignupRequest req) {
        String email = normalize(req.email());
        if (users.existsByEmail(email)) {
            throw new ConflictException("An account with this email already exists");
        }
        User user = users.save(new User(req.name().trim(), email, encoder.encode(req.password())));
        return tokensFor(user);
    }

    // Not @Transactional: failed attempts are counted in memory and must not depend on a transaction.
    public Session login(LoginRequest req) {
        String email = normalize(req.email());

        long wait = limiter.secondsUntilAllowed(email);
        if (wait > 0) {
            long minutes = Math.max(1, (wait + 59) / 60);
            throw new TooManyRequestsException(
                    "Too many failed logins. Try again in about " + minutes + " minute" + (minutes == 1 ? "" : "s") + ".",
                    wait);
        }

        // Same message for "no such user" and "wrong password" so the API does not reveal which emails exist.
        User user = users.findByEmail(email).orElse(null);
        if (user == null || !encoder.matches(req.password(), user.getPasswordHash())) {
            limiter.recordFailure(email);
            throw new UnauthorizedException("Invalid email or password");
        }
        limiter.recordSuccess(email);
        try {
            refreshTokens.deleteExpired(); // housekeeping must never fail a login
        } catch (RuntimeException ignored) {
            // Old rows are removed on the next login instead.
        }
        return tokensFor(user);
    }

    // Not @Transactional: the token service commits its own changes, including "revoke everything" on reuse.
    public Session refresh(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new UnauthorizedException("Invalid or expired refresh token");
        }
        RefreshTokenService.Rotation rotation = refreshTokens.rotate(refreshToken);
        User user = users.findById(rotation.userId())
                .orElseThrow(() -> new UnauthorizedException("Invalid or expired refresh token"));
        return new Session(new AuthResponse(jwt.accessToken(user.getId()), jwt.accessTtlSeconds(), UserDto.from(user)),
                rotation.newRefreshToken());
    }

    /** Ends this session only. Always succeeds, so the app can log out even with a stale token. */
    public void logout(String refreshToken) {
        if (refreshToken != null && !refreshToken.isBlank()) {
            refreshTokens.revoke(refreshToken);
        }
    }

    /** Ends every session of the user. Access tokens already issued still work until they expire (15 minutes). */
    public void logoutEverywhere(Long userId) {
        refreshTokens.revokeAll(userId);
    }

    private Session tokensFor(User user) {
        AuthResponse body = new AuthResponse(jwt.accessToken(user.getId()), jwt.accessTtlSeconds(), UserDto.from(user));
        return new Session(body, refreshTokens.issue(user.getId()));
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
