package com.rajpolymath.dreamex.auth;

import com.rajpolymath.dreamex.user.UserResponse;

public record AuthResponse(String accessToken, String tokenType, long expiresInSeconds, UserResponse user) {
}
