package com.rajpolymath.dreamex.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rajpolymath.dreamex.common.error.ApiError;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Slows down password guessing and mass sign-ups: limits login and register attempts per phone/network address.
 * Counts are kept in memory, which is enough for one server.
 */
@Component
public class AuthRateLimitFilter extends OncePerRequestFilter {

    private static final Duration LOGIN_WINDOW = Duration.ofMinutes(5);
    private static final Duration REGISTER_WINDOW = Duration.ofHours(1);

    private final int loginLimit;
    private final int registerLimit;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final Map<String, Deque<Long>> attempts = new ConcurrentHashMap<>();

    public AuthRateLimitFilter(@Value("${dreamex.rate-limit.logins-per-5-minutes:10}") int loginLimit,
                               @Value("${dreamex.rate-limit.registrations-per-hour:5}") int registerLimit,
                               ObjectMapper objectMapper) {
        this.loginLimit = loginLimit;
        this.registerLimit = registerLimit;
        this.objectMapper = objectMapper;
        this.clock = Clock.systemUTC();
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return !"POST".equals(request.getMethod())
                || !(path.equals("/api/auth/login") || path.equals("/api/auth/register")
                || path.equals("/api/auth/forgot-password") || path.equals("/api/auth/reset-password"));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        // Guessing (login, reset code) gets the login limit; creating things (accounts, emails) the stricter one.
        boolean guessing = path.endsWith("/login") || path.endsWith("/reset-password");
        int limit = guessing ? loginLimit : registerLimit;
        Duration window = guessing ? LOGIN_WINDOW : REGISTER_WINDOW;
        String key = path + ":" + clientAddress(request);

        if (!allow(key, limit, window)) {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setHeader("Retry-After", String.valueOf(window.toSeconds()));
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            objectMapper.writeValue(response.getOutputStream(), ApiError.of(429, "Too Many Requests",
                    "Too many attempts. Please wait a few minutes and try again.", request.getRequestURI()));
            return;
        }
        chain.doFilter(request, response);
    }

    boolean allow(String key, int limit, Duration window) {
        long now = clock.millis();
        long oldest = now - window.toMillis();
        Deque<Long> times = attempts.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (times) {
            while (!times.isEmpty() && times.peekFirst() < oldest) times.pollFirst();
            if (times.size() >= limit) return false;
            times.addLast(now);
        }
        if (attempts.size() > 50_000) attempts.clear(); // keep memory bounded
        return true;
    }

    /** The phone's real address: Cloudflare's header in front of Render first, then X-Forwarded-For. */
    private static String clientAddress(HttpServletRequest request) {
        String cloudflare = request.getHeader("CF-Connecting-IP");
        if (cloudflare != null && !cloudflare.isBlank()) return cloudflare.trim();
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
