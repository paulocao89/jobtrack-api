package com.paulocao.jobtrack.security;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtSecretGuardTest {

    private static JwtProperties props(String secret) {
        return new JwtProperties(secret, Duration.ofHours(2));
    }

    @Test
    void refusesThePlaceholderSecretsShippedInTheRepo() {
        assertThatThrownBy(() -> new JwtSecretGuard(props("local-dev-secret-change-me-0123456789-abcdefghij")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");
        assertThat(JwtSecretGuard.isPlaceholder("change-this-to-a-long-random-string-at-least-32-chars")).isTrue();
        assertThat(JwtSecretGuard.isPlaceholder("CHANGE-ME-with-capitals-still-counts-0123456")).isTrue();
    }

    @Test
    void acceptsARealRandomSecret() {
        assertThatCode(() -> new JwtSecretGuard(props("q8Zr1vN4xKp0Lw7sT2bYc9HfJ3mD6uEa5gQ")))
                .doesNotThrowAnyException();
    }
}
