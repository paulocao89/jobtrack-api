package com.paulocao.jobtrack.auth;

import com.paulocao.jobtrack.auth.AuthDtos.AuthResponse;
import com.paulocao.jobtrack.auth.AuthDtos.LoginRequest;
import com.paulocao.jobtrack.auth.AuthDtos.RegisterRequest;
import com.paulocao.jobtrack.common.ConflictException;
import com.paulocao.jobtrack.security.TokenService;
import com.paulocao.jobtrack.user.AppUser;
import com.paulocao.jobtrack.user.UserRepository;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Business logic for creating accounts and logging in. */
@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;

    // Constructor injection: Spring sees this constructor and passes in the beans.
    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, TokenService tokenService) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (users.existsByUsername(request.username())) {
            throw new ConflictException("Username is already taken");
        }
        AppUser user = new AppUser(request.username(), passwordEncoder.encode(request.password()));
        users.save(user);
        return tokenFor(user.getUsername());
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        AppUser user = users.findByUsername(request.username())
                .orElseThrow(() -> new BadCredentialsException("Invalid username or password"));
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            // Same message for "no such user" and "wrong password" so attackers can't tell which.
            throw new BadCredentialsException("Invalid username or password");
        }
        return tokenFor(user.getUsername());
    }

    private AuthResponse tokenFor(String username) {
        return new AuthResponse(
                tokenService.issueToken(username),
                "Bearer",
                tokenService.expiration().toSeconds());
    }
}
