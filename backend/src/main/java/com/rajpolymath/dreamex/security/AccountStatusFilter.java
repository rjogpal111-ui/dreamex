package com.rajpolymath.dreamex.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rajpolymath.dreamex.auth.AuthService;
import com.rajpolymath.dreamex.common.error.ApiError;
import com.rajpolymath.dreamex.user.AccountState;
import com.rajpolymath.dreamex.user.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;
import java.util.Set;

/**
 * Runs after the login token is read. Turns away banned accounts and deleted ones, and lets people who have
 * not confirmed their email look around but not post, comment, like, follow or message yet.
 */
@Component
public class AccountStatusFilter extends OncePerRequestFilter {

    static final String CONFIRM_EMAIL = "Please confirm your email first. We sent a 6-digit code to your inbox.";

    /** What someone with an unconfirmed email may still change. */
    private static final Set<String> ALLOWED_BEFORE_CONFIRMING = Set.of(
            "/api/users/me/verify-email",
            "/api/users/me/verify-email/resend",
            "/api/users/me/password",
            "/api/users/me/delete",
            "/api/devices",
            "/api/devices/remove",
            "/api/notifications/read-all");

    /** Watching counts as a view even before the email is confirmed. */
    private static final java.util.regex.Pattern VIEW = java.util.regex.Pattern.compile("/api/videos/\\d+/view");

    private final UserRepository users;
    private final ObjectMapper objectMapper;

    public AccountStatusFilter(UserRepository users, ObjectMapper objectMapper) {
        this.users = users;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Long userId) {
            Optional<AccountState> state = users.findAccountState(userId);
            if (state.isEmpty()) {
                // The account was deleted; its old token no longer counts.
                SecurityContextHolder.clearContext();
            } else if (state.get().bannedAt() != null) {
                write(request, response, HttpStatus.UNAUTHORIZED, AuthService.SUSPENDED);
                return;
            } else if (!state.get().emailVerified() && isChange(request)
                    && !ALLOWED_BEFORE_CONFIRMING.contains(path(request))
                    && !VIEW.matcher(path(request)).matches()
                    && !path(request).startsWith("/api/auth/")) {
                write(request, response, HttpStatus.FORBIDDEN, CONFIRM_EMAIL);
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private static boolean isChange(HttpServletRequest request) {
        String method = request.getMethod();
        return !("GET".equals(method) || "HEAD".equals(method) || "OPTIONS".equals(method));
    }

    private static String path(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String context = request.getContextPath();
        return context != null && !context.isEmpty() && uri.startsWith(context) ? uri.substring(context.length()) : uri;
    }

    private void write(HttpServletRequest request, HttpServletResponse response, HttpStatus status, String message)
            throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(),
                ApiError.of(status.value(), status.getReasonPhrase(), message, request.getRequestURI()));
    }
}
