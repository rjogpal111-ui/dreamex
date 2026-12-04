package com.rajpolymath.dreamex.social;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Objects;

@Entity
@Table(name = "video_likes")
@IdClass(VideoLike.Key.class)
public class VideoLike {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Id
    @Column(name = "video_id")
    private Long videoId;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    protected VideoLike() {
    }

    public VideoLike(Long userId, Long videoId) {
        this.userId = userId;
        this.videoId = videoId;
        this.createdAt = LocalDateTime.now(ZoneOffset.UTC);
    }

    public static class Key implements Serializable {
        private Long userId;
        private Long videoId;

        public Key() {
        }

        public Key(Long userId, Long videoId) {
            this.userId = userId;
            this.videoId = videoId;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Key k && Objects.equals(userId, k.userId) && Objects.equals(videoId, k.videoId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(userId, videoId);
        }
    }
}
