package com.splitter.auth;

import com.splitter.user.UserDto;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record SignupRequest(
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Email @Size(max = 255) String email,
            // BCrypt only uses the first 72 bytes, so cap the length instead of silently truncating.
            @NotBlank @Size(min = 8, max = 72) String password) {
    }

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {
    }

    /** What the browser gets in the response body. The refresh token is deliberately not here: it travels in a cookie. */
    public record AuthResponse(String accessToken, long expiresInSeconds, UserDto user) {
    }

    /** Server-side result of signing in or refreshing: the body plus the refresh token for the cookie. */
    public record Session(AuthResponse response, String refreshToken) {
    }
}
