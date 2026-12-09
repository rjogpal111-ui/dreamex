package com.rajpolymath.dreamex.safety;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

/** A user's complaint about a video or another user. OPEN until a moderator deals with it. */
@Entity
@Table(name = "reports")
public class Report {

    public enum Status { OPEN, RESOLVED, DISMISSED }

    /** What the moderator did about it. */
    public enum Action { DISMISSED, VIDEO_REMOVED, USER_BANNED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "reporter_id", nullable = false)
    private Long reporterId;

    @Column(name = "video_id")
    private Long videoId;

    @Column(name = "user_id")
    private Long userId;

    @Column(nullable = false, length = 500)
    private String reason;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Status status = Status.OPEN;

    @Enumerated(EnumType.STRING)
    @Column(length = 32)
    private Action action;

    @Column(name = "resolved_by")
    private Long resolvedBy;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    protected Report() {
    }

    public Report(Long reporterId, Long videoId, Long userId, String reason) {
        this.reporterId = reporterId;
        this.videoId = videoId;
        this.userId = userId;
        this.reason = reason;
        this.createdAt = LocalDateTime.now(ZoneOffset.UTC);
    }

    public void close(Action action, Long moderatorId) {
        this.status = action == Action.DISMISSED ? Status.DISMISSED : Status.RESOLVED;
        this.action = action;
        this.resolvedBy = moderatorId;
        this.resolvedAt = LocalDateTime.now(ZoneOffset.UTC);
    }

    public Long getId() {
        return id;
    }

    public Long getReporterId() {
        return reporterId;
    }

    public Long getVideoId() {
        return videoId;
    }

    public Long getUserId() {
        return userId;
    }

    public String getReason() {
        return reason;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public Status getStatus() {
        return status;
    }

    public Action getAction() {
        return action;
    }

    public Long getResolvedBy() {
        return resolvedBy;
    }

    public LocalDateTime getResolvedAt() {
        return resolvedAt;
    }
}
