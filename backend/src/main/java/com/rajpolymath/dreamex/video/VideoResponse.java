package com.rajpolymath.dreamex.video;

import com.rajpolymath.dreamex.user.ProfileResponse;

import java.time.LocalDateTime;

public record VideoResponse(Long id, String caption, String videoUrl, String thumbnailUrl,
                            Double durationSeconds, Integer width, Integer height,
                            ProfileResponse author, LocalDateTime createdAt,
                            long likeCount, long commentCount, boolean likedByMe,
                            long viewCount) {
}
