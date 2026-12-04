package com.rajpolymath.dreamex.user;

import java.time.LocalDateTime;

/** The logged-in user's own account. Includes the email; never the password hash. */
public record UserResponse(Long id, String email, String username, String displayName,
                           String bio, String avatarUrl, LocalDateTime createdAt) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getUsername(),
                user.getDisplayName(), user.getBio(), user.getAvatarUrl(), user.getCreatedAt());
    }
}
