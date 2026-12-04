package com.rajpolymath.dreamex.user;

import java.time.LocalDateTime;

/** What the app is allowed to see about a user. Never includes the password hash. */
public record UserResponse(Long id, String email, String username, String displayName, LocalDateTime createdAt) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getUsername(),
                user.getDisplayName(), user.getCreatedAt());
    }
}
