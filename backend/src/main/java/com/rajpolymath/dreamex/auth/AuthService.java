package com.rajpolymath.dreamex.auth;

import com.rajpolymath.dreamex.common.error.ConflictException;
import com.rajpolymath.dreamex.security.JwtService;
import com.rajpolymath.dreamex.user.User;
import com.rajpolymath.dreamex.user.UserRepository;
import com.rajpolymath.dreamex.user.UserResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Locale;
import java.util.Set;

@Service
public class AuthService {

    /** Usernames that would clash with API addresses like /api/users/me. */
    private static final Set<String> RESERVED_USERNAMES = Set.of("me", "search", "admin", "dreamex");

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = normalize(request.email());
        String username = normalize(request.username());

        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("Email already registered");
        }
        if (RESERVED_USERNAMES.contains(username) || userRepository.existsByUsername(username)) {
            throw new ConflictException("Username already taken");
        }

        String displayName = StringUtils.hasText(request.displayName())
                ? request.displayName().trim()
                : request.username().trim();
        User user = userRepository.save(
                new User(email, username, displayName, passwordEncoder.encode(request.password())));
        return tokenFor(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(normalize(request.email()))
                .orElseThrow(InvalidCredentialsException::new);
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }
        return tokenFor(user);
    }

    private AuthResponse tokenFor(User user) {
        return new AuthResponse(jwtService.createToken(user.getId()), "Bearer",
                jwtService.expirationSeconds(), UserResponse.from(user));
    }

    private static String normalize(String value) {
        return value.trim().toLowerCase(Locale.ROOT);
    }
}
