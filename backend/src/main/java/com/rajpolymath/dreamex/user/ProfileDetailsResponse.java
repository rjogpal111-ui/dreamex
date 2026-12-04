package com.rajpolymath.dreamex.user;

import java.time.LocalDateTime;

/** A public profile plus counts, and whether the viewer follows this person. */
public record ProfileDetailsResponse(Long id, String username, String displayName, String bio, String avatarUrl,
                                     LocalDateTime createdAt, long followerCount, long followingCount,
                                     long videoCount, boolean followedByMe, boolean me,
                                     boolean blockedByMe) {
}
