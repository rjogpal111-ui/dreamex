package com.rajpolymath.dreamex.moderation;

import java.time.LocalDateTime;

/**
 * One report as a moderator sees it. video is null for a report about a person, or once the video is removed.
 * reportedUser is the person reported, or the video's author.
 */
public record ReportResponse(
        Long id,
        String reason,
        String status,
        String action,
        LocalDateTime createdAt,
        LocalDateTime resolvedAt,
        String reporterUsername,
        String resolvedByUsername,
        ReportedVideo video,
        ReportedUser reportedUser,
        long reportsOnTarget) {

    public record ReportedVideo(Long id, String caption, String videoUrl, String thumbnailUrl) {
    }

    public record ReportedUser(Long id, String username, String displayName, String avatarUrl, boolean banned) {
    }
}
