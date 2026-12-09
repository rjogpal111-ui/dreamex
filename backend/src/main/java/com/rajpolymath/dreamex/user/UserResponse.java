package com.rajpolymath.dreamex.user;

import java.time.LocalDateTime;

/**
 * The logged-in user's own account. Includes the email; never the password hash.
 * emailVerified false means the app should ask for the emailed code; admin true shows the report review screen.
 */
public record UserResponse(Long id, String email, String username, String displayName,
                           String bio, String avatarUrl, LocalDateTime createdAt,
                           boolean emailVerified, boolean admin) {

    public static UserResponse from(User user, boolean admin) {
        return new UserResponse(user.getId(), user.getEmail(), user.getUsername(),
                user.getDisplayName(), user.getBio(), user.getAvatarUrl(), user.getCreatedAt(),
                user.isEmailVerified(), admin);
    }
}
