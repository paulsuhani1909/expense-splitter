package com.splitter.auth;

import com.splitter.auth.AuthDtos.AuthResponse;
import com.splitter.auth.AuthDtos.LoginRequest;
import com.splitter.auth.AuthDtos.RefreshRequest;
import com.splitter.auth.AuthDtos.SignupRequest;
import com.splitter.common.ConflictException;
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

    public AuthService(UserRepository users, PasswordEncoder encoder, JwtService jwt) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
    }

    @Transactional
    public AuthResponse signup(SignupRequest req) {
        String email = normalize(req.email());
        if (users.existsByEmail(email)) {
            throw new ConflictException("An account with this email already exists");
        }
        User user = users.save(new User(req.name().trim(), email, encoder.encode(req.password())));
        return tokensFor(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest req) {
        // Same message for "no such user" and "wrong password" so the API does not reveal which emails exist.
        User user = users.findByEmail(normalize(req.email()))
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password"));
        if (!encoder.matches(req.password(), user.getPasswordHash())) {
            throw new UnauthorizedException("Invalid email or password");
        }
        return tokensFor(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse refresh(RefreshRequest req) {
        Long userId = jwt.parse(req.refreshToken(), JwtService.TokenType.REFRESH)
                .orElseThrow(() -> new UnauthorizedException("Invalid or expired refresh token"));
        User user = users.findById(userId)
                .orElseThrow(() -> new UnauthorizedException("Invalid or expired refresh token"));
        return tokensFor(user);
    }

    private AuthResponse tokensFor(User user) {
        return new AuthResponse(jwt.accessToken(user.getId()), jwt.refreshToken(user.getId()),
                jwt.accessTtlSeconds(), UserDto.from(user));
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
