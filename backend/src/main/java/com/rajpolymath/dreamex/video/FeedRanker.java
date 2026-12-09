package com.rajpolymath.dreamex.video;

import com.rajpolymath.dreamex.social.CommentRepository;
import com.rajpolymath.dreamex.social.VideoLikeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Works out each video's "For you" rank. Likes, comments and views push a video up; age pulls it down,
 * so a new video with a few likes can beat an old one with many. Scores are stored on the video and refreshed
 * every 10 minutes, so the feed itself is one quick sorted query.
 */
@Component
public class FeedRanker {

    private static final Logger log = LoggerFactory.getLogger(FeedRanker.class);

    /** Videos older than this drop to score 0 and only show after everything newer. */
    static final Duration WINDOW = Duration.ofDays(30);
    private static final int BATCH = 500;

    static final double LIKE_POINTS = 3;
    static final double COMMENT_POINTS = 4;
    static final double VIEW_POINTS = 0.2;
    /** How fast age pulls a video down: higher sinks old videos faster. */
    static final double GRAVITY = 1.5;

    private final VideoRepository videos;
    private final VideoLikeRepository likes;
    private final CommentRepository comments;

    public FeedRanker(VideoRepository videos, VideoLikeRepository likes, CommentRepository comments) {
        this.videos = videos;
        this.likes = likes;
        this.comments = comments;
    }

    /** points / (hours old + 2) ^ 1.5, where every video starts with 1 point. */
    public static double score(long likeCount, long commentCount, long viewCount, double ageHours) {
        double points = 1 + likeCount * LIKE_POINTS + commentCount * COMMENT_POINTS + viewCount * VIEW_POINTS;
        return points / Math.pow(Math.max(ageHours, 0) + 2, GRAVITY);
    }

    @Scheduled(initialDelayString = "${dreamex.feed.first-rank-after-ms:20000}",
            fixedDelayString = "${dreamex.feed.rank-every-ms:600000}")
    @Transactional
    public void recompute() {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        LocalDateTime since = now.minus(WINDOW);
        videos.clearScoresBefore(since);
        List<Object[]> recent = videos.idsCreatedSince(since);
        for (int start = 0; start < recent.size(); start += BATCH) {
            List<Object[]> batch = recent.subList(start, Math.min(start + BATCH, recent.size()));
            List<Long> ids = batch.stream().map(row -> (Long) row[0]).toList();
            Map<Long, Long> likeCounts = counts(likes.countByVideoIds(ids));
            Map<Long, Long> commentCounts = counts(comments.countByVideoIds(ids));
            for (Object[] row : batch) {
                Long id = (Long) row[0];
                double ageHours = Duration.between((LocalDateTime) row[1], now).toMinutes() / 60.0;
                videos.setScore(id, score(likeCounts.getOrDefault(id, 0L), commentCounts.getOrDefault(id, 0L),
                        ((Number) row[2]).longValue(), ageHours));
            }
        }
        log.debug("Ranked {} recent videos", recent.size());
    }

    private static Map<Long, Long> counts(List<Object[]> rows) {
        Map<Long, Long> result = new HashMap<>();
        for (Object[] row : rows) result.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
        return result;
    }
}
