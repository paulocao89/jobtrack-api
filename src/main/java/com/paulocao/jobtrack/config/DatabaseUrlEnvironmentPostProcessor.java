package com.paulocao.jobtrack.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.Profiles;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Lets self-hosters paste the connection string their database provider gives them
 * (Neon, Supabase, Render, Railway...) into one DATABASE_URL variable, e.g.
 *
 *   postgresql://user:password@host/dbname?sslmode=require
 *
 * Spring expects a JDBC URL plus a separate username and password, so this runs
 * before the app starts and converts one into the other. If DATABASE_URL isn't set,
 * nothing changes and the DB_URL / DB_USERNAME / DB_PASSWORD settings are used.
 *
 * Registered in META-INF/spring.factories.
 */
public class DatabaseUrlEnvironmentPostProcessor implements EnvironmentPostProcessor {

    static final String VARIABLE = "DATABASE_URL";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        String databaseUrl = environment.getProperty(VARIABLE);
        if (databaseUrl == null || databaseUrl.isBlank()) {
            // In production, a missing database setting would otherwise fall back to localhost
            // and fail with a confusing "connection refused". Say what's actually wrong instead.
            if (environment.acceptsProfiles(Profiles.of("prod")) && environment.getProperty("DB_URL") == null) {
                throw new IllegalStateException("No database is configured. Set the DATABASE_URL environment variable "
                        + "to your Postgres connection string (postgresql://user:password@host/database).");
            }
            return;
        }
        Map<String, Object> properties = Map.copyOf(toDatasourceProperties(databaseUrl));
        environment.getPropertySources().addFirst(new MapPropertySource("jobtrackDatabaseUrl", properties));
    }

    /** Converts postgresql://user:pass@host:port/db?params into Spring datasource properties. */
    static Map<String, String> toDatasourceProperties(String databaseUrl) {
        URI uri;
        try {
            uri = URI.create(clean(databaseUrl));
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException(VARIABLE + " is not a valid URL. Expected postgresql://user:password@host/database");
        }

        String scheme = uri.getScheme();
        if (!"postgresql".equals(scheme) && !"postgres".equals(scheme)) {
            throw new IllegalStateException(VARIABLE + " must start with postgresql:// (got " + scheme + "://)");
        }

        String userInfo = uri.getRawUserInfo();
        if (userInfo == null || !userInfo.contains(":")) {
            throw new IllegalStateException(VARIABLE + " must include a username and password: postgresql://user:password@host/database");
        }
        if (uri.getHost() == null) {
            throw new IllegalStateException(VARIABLE + " is missing the host name");
        }

        int colon = userInfo.indexOf(':');
        String username = decode(userInfo.substring(0, colon));
        String password = decode(userInfo.substring(colon + 1));

        StringBuilder jdbcUrl = new StringBuilder("jdbc:postgresql://").append(uri.getHost());
        if (uri.getPort() != -1) {
            jdbcUrl.append(':').append(uri.getPort());
        }
        String path = uri.getRawPath();
        jdbcUrl.append(path == null || path.isEmpty() ? "/" : path);

        String query = keepSupportedParameters(uri.getRawQuery());
        if (!query.isEmpty()) {
            jdbcUrl.append('?').append(query);
        }

        return Map.of(
                "spring.datasource.url", jdbcUrl.toString(),
                "spring.datasource.username", username,
                "spring.datasource.password", password);
    }

    /** Drops libpq-only parameters the Java driver doesn't understand (Neon adds channel_binding). */
    private static String keepSupportedParameters(String rawQuery) {
        if (rawQuery == null || rawQuery.isBlank()) {
            return "";
        }
        return Arrays.stream(rawQuery.split("&"))
                .filter(param -> !param.isBlank() && !param.startsWith("channel_binding="))
                .collect(Collectors.joining("&"));
    }

    /**
     * Forgives common copy-paste slips: surrounding spaces or quotes, or the whole
     * psql command that some providers show (psql 'postgresql://...').
     */
    static String clean(String raw) {
        String value = raw.trim();
        if (value.startsWith("psql ")) {
            value = value.substring("psql ".length()).trim();
        }
        boolean singleQuoted = value.length() >= 2 && value.startsWith("'") && value.endsWith("'");
        boolean doubleQuoted = value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"");
        if (singleQuoted || doubleQuoted) {
            value = value.substring(1, value.length() - 1).trim();
        }
        return value;
    }

    private static String decode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }
}
