package com.paulocao.jobtrack.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Who can call what.
 *  - /api/auth/**, the web interface's files, and the Swagger docs are public.
 *  - Everything else needs "Authorization: Bearer <jwt>".
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // CSRF protects cookie-based sessions. We use tokens in a header instead, so it's not needed.
                .csrf(csrf -> csrf.disable())
                // No server-side sessions: every request carries its own token.
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/auth/**").permitAll()
                        // The web interface's static files are public; its data calls still need a token.
                        .requestMatchers("/", "/index.html", "/favicon.svg", "/css/**", "/js/**").permitAll()
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        // Health check for hosting platforms and uptime monitors
                        .requestMatchers("/actuator/health").permitAll()
                        // Spring Boot forwards unexpected errors to /error; keep it public so a 500 isn't masked as a 401.
                        .requestMatchers("/error").permitAll()
                        .anyRequest().authenticated())
                // Validate incoming JWTs with the JwtDecoder bean from JwtConfig.
                .oauth2ResourceServer(oauth -> oauth.jwt(Customizer.withDefaults()));
        return http.build();
    }

    /** BCrypt hashes passwords with a random salt; the same password never hashes the same way twice. */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
