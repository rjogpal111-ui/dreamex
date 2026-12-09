package com.rajpolymath.dreamex.video;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Objects;

/** The last time a person watched a video. */
@Entity
@Table(name = "video_views")
@IdClass(VideoView.Key.class)
public class VideoView {

    @Id
    @Column(name = "video_id")
    private Long videoId;

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "viewed_at", nullable = false)
    private LocalDateTime viewedAt;

    protected VideoView() {
    }

    public VideoView(Long videoId, Long userId, LocalDateTime viewedAt) {
        this.videoId = videoId;
        this.userId = userId;
        this.viewedAt = viewedAt;
    }

    public LocalDateTime getViewedAt() {
        return viewedAt;
    }

    public void setViewedAt(LocalDateTime viewedAt) {
        this.viewedAt = viewedAt;
    }

    public static class Key implements Serializable {
        private Long videoId;
        private Long userId;

        public Key() {
        }

        public Key(Long videoId, Long userId) {
            this.videoId = videoId;
            this.userId = userId;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Key k && Objects.equals(videoId, k.videoId) && Objects.equals(userId, k.userId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(videoId, userId);
        }
    }
}
