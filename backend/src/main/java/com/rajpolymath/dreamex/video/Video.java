package com.rajpolymath.dreamex.video;

import com.rajpolymath.dreamex.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Entity
@Table(name = "videos")
public class Video {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id", nullable = false)
    private User author;

    @Column(name = "public_id", nullable = false, unique = true)
    private String publicId;

    @Column(length = 2200)
    private String caption;

    @Column(name = "duration_seconds")
    private Double durationSeconds;

    private Integer width;

    private Integer height;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "view_count", nullable = false)
    private long viewCount;

    /** "For you" rank. Set by FeedRanker; higher shows first. */
    @Column(nullable = false)
    private double score;

    protected Video() {
    }

    public Video(User author, String publicId, String caption, Double durationSeconds,
                 Integer width, Integer height) {
        this.author = author;
        this.publicId = publicId;
        this.caption = caption;
        this.durationSeconds = durationSeconds;
        this.width = width;
        this.height = height;
    }

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now(ZoneOffset.UTC);
        score = FeedRanker.score(0, 0, 0, 0);
    }

    public long getViewCount() {
        return viewCount;
    }

    public double getScore() {
        return score;
    }

    public Long getId() {
        return id;
    }

    public User getAuthor() {
        return author;
    }

    public String getPublicId() {
        return publicId;
    }

    public String getCaption() {
        return caption;
    }

    public Double getDurationSeconds() {
        return durationSeconds;
    }

    public Integer getWidth() {
        return width;
    }

    public Integer getHeight() {
        return height;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
