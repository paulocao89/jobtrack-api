package com.paulocao.jobtrack.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Request/response bodies for /api/auth. Java records are a compact way to
 * write immutable data classes; Jackson converts them to and from JSON.
 */
public final class AuthDtos {

    private AuthDtos() {
    }

    public record RegisterRequest(
            @NotBlank
            @Size(min = 3, max = 50)
            @Pattern(regexp = "^[a-zA-Z0-9._-]+$", message = "may only contain letters, numbers, '.', '_' and '-'")
            String username,

            @NotBlank
            @Size(min = 8, max = 72, message = "must be between 8 and 72 characters")
            String password) {
    }

    public record LoginRequest(
            @NotBlank String username,
            @NotBlank String password) {
    }

    public record AuthResponse(
            String token,
            String tokenType,
            long expiresInSeconds) {
    }
}
