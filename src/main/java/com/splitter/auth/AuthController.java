package com.splitter.auth;

import com.splitter.auth.AuthDtos.AuthResponse;
import com.splitter.auth.AuthDtos.LoginRequest;
import com.splitter.auth.AuthDtos.Session;
import com.splitter.auth.AuthDtos.SignupRequest;
import com.splitter.common.ForbiddenException;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService auth;
    private final RefreshCookie cookie;

    public AuthController(AuthService auth, RefreshCookie cookie) {
        this.auth = auth;
        this.cookie = cookie;
    }

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse signup(@Valid @RequestBody SignupRequest req, HttpServletResponse response) {
        return withCookie(auth.signup(req), response);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest req, HttpServletResponse response) {
        return withCookie(auth.login(req), response);
    }

    /** Trades the refresh cookie for a new access token (and a new cookie). */
    @PostMapping("/refresh")
    public AuthResponse refresh(
            @CookieValue(name = RefreshCookie.NAME, required = false) String refreshToken,
            @RequestHeader(name = RefreshCookie.REQUIRED_HEADER, required = false) String requestedWith,
            HttpServletResponse response) {
        requireHeader(requestedWith);
        return withCookie(auth.refresh(refreshToken), response);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(
            @CookieValue(name = RefreshCookie.NAME, required = false) String refreshToken,
            @RequestHeader(name = RefreshCookie.REQUIRED_HEADER, required = false) String requestedWith,
            HttpServletResponse response) {
        requireHeader(requestedWith);
        auth.logout(refreshToken);
        cookie.clear(response);
    }

    private AuthResponse withCookie(Session session, HttpServletResponse response) {
        cookie.set(response, session.refreshToken());
        return session.response();
    }

    private static void requireHeader(String value) {
        if (value == null || value.isBlank()) {
            throw new ForbiddenException("Missing " + RefreshCookie.REQUIRED_HEADER + " header");
        }
    }
}
