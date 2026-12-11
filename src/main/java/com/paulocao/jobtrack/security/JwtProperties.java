package com.paulocao.jobtrack.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Typed "jobtrack.jwt.*" settings from application.yml.
 */
@ConfigurationProperties(prefix = "jobtrack.jwt")
public record JwtProperties(String secret, Duration expiration) {

    public JwtProperties {
        if (secret == null || secret.length() < 32) {
            throw new IllegalStateException("jobtrack.jwt.secret must be at least 32 characters (256 bits) for HS256");
        }
        if (expiration == null) {
            expiration = Duration.ofHours(2);
        }
    }
}
