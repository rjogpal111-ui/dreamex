package com.rajpolymath.dreamex.moderation;

import com.rajpolymath.dreamex.common.error.BadRequestException;
import com.rajpolymath.dreamex.common.error.ResourceNotFoundException;
import com.rajpolymath.dreamex.media.CloudinaryService;
import com.rajpolymath.dreamex.safety.Report;
import com.rajpolymath.dreamex.safety.ReportRepository;
import com.rajpolymath.dreamex.user.User;
import com.rajpolymath.dreamex.user.UserRepository;
import com.rajpolymath.dreamex.video.Video;
import com.rajpolymath.dreamex.video.VideoRepository;
import com.rajpolymath.dreamex.video.VideoService;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Report review for moderators: list reports, dismiss them, remove videos, ban and unban people. */
@Service
public class ModerationService {

    static final int PAGE_SIZE = 30;

    private final AdminAccess adminAccess;
    private final ReportRepository reports;
    private final UserRepository users;
    private final VideoRepository videos;
    private final VideoService videoService;
    private final CloudinaryService cloudinary;

    public ModerationService(AdminAccess adminAccess, ReportRepository reports, UserRepository users,
                             VideoRepository videos, VideoService videoService, CloudinaryService cloudinary) {
        this.adminAccess = adminAccess;
        this.reports = reports;
        this.users = users;
        this.videos = videos;
        this.videoService = videoService;
        this.cloudinary = cloudinary;
    }

    /** open = waiting for review (oldest first); closed = already dealt with (newest first). */
    @Transactional(readOnly = true)
    public List<ReportResponse> list(Long adminId, boolean open, int page) {
        adminAccess.requireAdmin(adminId);
        PageRequest pageable = PageRequest.of(Math.max(page, 0), PAGE_SIZE);
        List<Report> found = open
                ? reports.findByStatusOrderByCreatedAtAscIdAsc(Report.Status.OPEN, pageable)
                : reports.findByStatusInOrderByResolvedAtDescIdDesc(
                        List.of(Report.Status.RESOLVED, Report.Status.DISMISSED), pageable);
        return toResponses(found);
    }

    @Transactional(readOnly = true)
    public long openCount(Long adminId) {
        adminAccess.requireAdmin(adminId);
        return reports.countByStatus(Report.Status.OPEN);
    }

    /** Nothing wrong here: close this one report. */
    @Transactional
    public ReportResponse dismiss(Long adminId, Long reportId) {
        User admin = adminAccess.requireAdmin(adminId);
        Report report = requireOpen(reportId);
        report.close(Report.Action.DISMISSED, admin.getId());
        return toResponses(List.of(reports.saveAndFlush(report))).get(0);
    }

    /** Takes the reported video down for everyone and closes every open report about it. */
    @Transactional
    public ReportResponse removeVideo(Long adminId, Long reportId) {
        User admin = adminAccess.requireAdmin(adminId);
        Report report = requireOpen(reportId);
        Long videoId = report.getVideoId();
        if (videoId == null) throw new BadRequestException("This report is not about a video");
        for (Report r : reports.openForVideo(videoId)) {
            r.close(Report.Action.VIDEO_REMOVED, admin.getId());
        }
        reports.flush();
        videoService.removeAsModerator(videoId);
        return toResponses(List.of(reports.findById(reportId).orElseThrow())).get(0);
    }

    /**
     * Bans the reported person (or the video's author): they cannot log in, and their profile and videos are hidden.
     * Closes every open report about them or their videos.
     */
    @Transactional
    public ReportResponse banUser(Long adminId, Long reportId) {
        User admin = adminAccess.requireAdmin(adminId);
        Report report = requireOpen(reportId);
        User target = targetOf(report);
        if (target.getId().equals(admin.getId()) || adminAccess.isAdmin(target)) {
            throw new BadRequestException("Moderators cannot be banned here");
        }
        target.setBannedAt(LocalDateTime.now(ZoneOffset.UTC));
        users.save(target);
        for (Report r : reports.openForUser(target.getId())) {
            r.close(Report.Action.USER_BANNED, admin.getId());
        }
        reports.flush();
        return toResponses(List.of(reports.findById(reportId).orElseThrow())).get(0);
    }

    @Transactional
    public void unban(Long adminId, String username) {
        adminAccess.requireAdmin(adminId);
        User user = users.findByUsername(username.trim().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        user.setBannedAt(null);
        users.save(user);
    }

    private Report requireOpen(Long reportId) {
        Report report = reports.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found"));
        if (report.getStatus() != Report.Status.OPEN) {
            throw new BadRequestException("This report was already dealt with");
        }
        return report;
    }

    private User targetOf(Report report) {
        if (report.getUserId() != null) {
            return users.findById(report.getUserId())
                    .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        }
        if (report.getVideoId() != null) {
            return videos.findWithAuthorById(report.getVideoId()).map(Video::getAuthor)
                    .orElseThrow(() -> new ResourceNotFoundException("Video not found"));
        }
        throw new BadRequestException("The reported video or person no longer exists");
    }

    /** Loads every person and video the reports mention in a few queries, not several per report. */
    private List<ReportResponse> toResponses(List<Report> found) {
        if (found.isEmpty()) return List.of();
        Set<Long> videoIds = found.stream().map(Report::getVideoId).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, Video> videoById = videos.findAllById(videoIds).stream()
                .collect(Collectors.toMap(Video::getId, Function.identity()));

        Set<Long> userIds = new HashSet<>();
        for (Report r : found) {
            userIds.add(r.getReporterId());
            if (r.getUserId() != null) userIds.add(r.getUserId());
            if (r.getResolvedBy() != null) userIds.add(r.getResolvedBy());
        }
        Map<Long, User> userById = new HashMap<>();
        users.findAllById(userIds).forEach(u -> userById.put(u.getId(), u));
        videoById.values().forEach(v -> userById.put(v.getAuthor().getId(), v.getAuthor()));

        Map<Long, Long> videoReports = videoIds.isEmpty() ? Map.of() : counts(reports.countByVideoIds(videoIds));
        Set<Long> reportedUserIds = found.stream().map(Report::getUserId).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, Long> userReports = reportedUserIds.isEmpty()
                ? Map.of() : counts(reports.countByUserIds(reportedUserIds));

        return found.stream().map(r -> {
            Video video = r.getVideoId() == null ? null : videoById.get(r.getVideoId());
            User reported = r.getUserId() != null ? userById.get(r.getUserId())
                    : video != null ? video.getAuthor() : null;
            long onTarget = r.getVideoId() != null ? videoReports.getOrDefault(r.getVideoId(), 1L)
                    : r.getUserId() != null ? userReports.getOrDefault(r.getUserId(), 1L) : 1L;
            return new ReportResponse(
                    r.getId(),
                    r.getReason(),
                    r.getStatus().name(),
                    r.getAction() == null ? null : r.getAction().name(),
                    r.getCreatedAt(),
                    r.getResolvedAt(),
                    usernameOf(userById.get(r.getReporterId())),
                    r.getResolvedBy() == null ? null : usernameOf(userById.get(r.getResolvedBy())),
                    video == null ? null : new ReportResponse.ReportedVideo(video.getId(), video.getCaption(),
                            cloudinary.videoUrl(video.getPublicId()), cloudinary.thumbnailUrl(video.getPublicId())),
                    reported == null ? null : new ReportResponse.ReportedUser(reported.getId(),
                            reported.getUsername(), reported.getDisplayName(), reported.getAvatarUrl(),
                            reported.isBanned()),
                    onTarget);
        }).toList();
    }

    private static String usernameOf(User user) {
        return user == null ? null : user.getUsername();
    }

    private static Map<Long, Long> counts(List<Object[]> rows) {
        Map<Long, Long> result = new HashMap<>();
        for (Object[] row : rows) {
            if (row[0] != null) result.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
        }
        return result;
    }
}
