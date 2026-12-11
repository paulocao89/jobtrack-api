package com.paulocao.jobtrack.security;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;

/**
 * Fail fast on insecure config: with the "prod" profile active, the app refuses
 * to start if the JWT signing secret is still one of the placeholder values
 * committed to this public repo. Anyone could read those and forge login tokens.
 *
 * Local runs (default profile) and Docker Compose (postgres profile) are unaffected.
 */
@Component
@Profile("prod")
public class JwtSecretGuard {

    private static final List<String> PLACEHOLDER_MARKERS = List.of("change-me", "change-this", "local-dev-secret");

    public JwtSecretGuard(JwtProperties props) {
        if (isPlaceholder(props.secret())) {
            throw new IllegalStateException(
                    "JWT secret is still a placeholder. Set the JWT_SECRET environment variable to a random "
                            + "value of at least 32 characters before running with the 'prod' profile.");
        }
    }

    static boolean isPlaceholder(String secret) {
        String lower = secret.toLowerCase(Locale.ROOT);
        return PLACEHOLDER_MARKERS.stream().anyMatch(lower::contains);
    }
}
