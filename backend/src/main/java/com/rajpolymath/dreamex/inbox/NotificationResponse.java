package com.rajpolymath.dreamex.inbox;

import com.rajpolymath.dreamex.user.ProfileResponse;

import java.time.LocalDateTime;

/** type is LIKE, COMMENT or FOLLOW. videoId and thumbnailUrl are set for likes and comments. */
public record NotificationResponse(Long id, String type, ProfileResponse actor, Long videoId, String thumbnailUrl,
                                   String text, boolean read, LocalDateTime createdAt) {
}
