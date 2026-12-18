package com.splitter.auth;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * The refresh token lives in an httpOnly cookie, so scripts on the page (and anything injected into it)
 * can never read it. The cookie is only sent to /api/v1/auth, SameSite=Lax stops other sites from
 * triggering it, and Secure keeps it off plain http (switch off with COOKIE_SECURE=false for local http).
 */
@Component
public class RefreshCookie {

    public static final String NAME = "refresh_token";
    public static final String PATH = "/api/v1/auth";
    /** Browsers cannot send this on a cross-site form post; requiring it is an extra guard on cookie endpoints. */
    public static final String REQUIRED_HEADER = "X-Requested-With";

    private final boolean secure;
    private final long ttlDays;

    public RefreshCookie(@Value("${app.cookie.secure:true}") boolean secure, JwtProperties jwt) {
        this.secure = secure;
        this.ttlDays = jwt.refreshTtlDays();
    }

    public void set(HttpServletResponse response, String token) {
        response.addHeader(HttpHeaders.SET_COOKIE, build(token, Duration.ofDays(ttlDays)).toString());
    }

    public void clear(HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE, build("", Duration.ZERO).toString());
    }

    private ResponseCookie build(String value, Duration maxAge) {
        return ResponseCookie.from(NAME, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Lax")
                .path(PATH)
                .maxAge(maxAge)
                .build();
    }
}
