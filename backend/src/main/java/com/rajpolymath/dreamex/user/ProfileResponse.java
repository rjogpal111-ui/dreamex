package com.rajpolymath.dreamex.user;

import java.time.LocalDateTime;

/** What anyone can see about a user. No email. */
public record ProfileResponse(Long id, String username, String displayName, String bio,
                              String avatarUrl, LocalDateTime createdAt) {

    public static ProfileResponse from(User user) {
        return new ProfileResponse(user.getId(), user.getUsername(), user.getDisplayName(),
                user.getBio(), user.getAvatarUrl(), user.getCreatedAt());
    }
}
