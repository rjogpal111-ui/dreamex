package com.rajpolymath.dreamex.video;

import com.rajpolymath.dreamex.common.error.BadRequestException;
import com.rajpolymath.dreamex.common.error.ConflictException;
import com.rajpolymath.dreamex.common.error.ForbiddenException;
import com.rajpolymath.dreamex.common.error.ResourceNotFoundException;
import com.rajpolymath.dreamex.media.CloudinaryService;
import com.rajpolymath.dreamex.media.MediaKind;
import com.rajpolymath.dreamex.social.CommentRepository;
import com.rajpolymath.dreamex.social.VideoLikeRepository;
import com.rajpolymath.dreamex.user.ProfileResponse;
import com.rajpolymath.dreamex.user.User;
import com.rajpolymath.dreamex.user.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class VideoService {

    static final int PAGE_SIZE = 20;

    /** Watching the same video again within this time counts as one view. */
    static final Duration VIEW_REPEAT_GAP = Duration.ofHours(6);

    private final VideoRepository videoRepository;
    private final UserRepository userRepository;
    private final CloudinaryService cloudinary;
    private final VideoLikeRepository likeRepository;
    private final CommentRepository commentRepository;
    private final VideoViewRepository viewRepository;

    public VideoService(VideoRepository videoRepository, UserRepository userRepository,
                        CloudinaryService cloudinary, VideoLikeRepository likeRepository,
                        CommentRepository commentRepository, VideoViewRepository viewRepository) {
        this.viewRepository = viewRepository;
        this.videoRepository = videoRepository;
        this.userRepository = userRepository;
        this.cloudinary = cloudinary;
        this.likeRepository = likeRepository;
        this.commentRepository = commentRepository;
    }

    @Transactional
    public VideoResponse create(Long userId, CreateVideoRequest request) {
        String publicId = request.publicId().trim();
        if (!cloudinary.belongsTo(publicId, MediaKind.VIDEO, userId)) {
            throw new BadRequestException("This video was not uploaded with your upload ticket");
        }
        if (videoRepository.existsByPublicId(publicId)) {
            throw new ConflictException("This video is already posted");
        }
        User author = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        String caption = request.caption() == null || request.caption().isBlank() ? null : request.caption().trim();
        Video video = videoRepository.saveAndFlush(new Video(author, publicId, caption,
                request.durationSeconds(), request.width(), request.height()));
        return toResponse(video, 0, 0, false);
    }

    @Transactional(readOnly = true)
    public VideoResponse get(Long viewerId, Long id) {
        Video video = videoRepository.findWithAuthorById(id)
                .filter(v -> !v.getAuthor().isBanned())
                .orElseThrow(() -> new ResourceNotFoundException("Video not found"));
        return toResponses(viewerId, List.of(video)).get(0);
    }

    /** Only the person who posted a video can delete it. */
    @Transactional
    public void delete(Long userId, Long videoId) {
        Video video = videoRepository.findWithAuthorById(videoId)
                .orElseThrow(() -> new ResourceNotFoundException("Video not found"));
        if (!video.getAuthor().getId().equals(userId)) {
            throw new ForbiddenException("You can only delete your own videos");
        }
        remove(video);
    }

    /** Takes a video down for breaking the rules. Moderators only: the caller checks that. */
    @Transactional
    public void removeAsModerator(Long videoId) {
        remove(videoRepository.findById(videoId)
                .orElseThrow(() -> new ResourceNotFoundException("Video not found")));
    }

    private void remove(Video video) {
        String publicId = video.getPublicId();
        videoRepository.delete(video);
        videoRepository.flush();
        cloudinary.delete(publicId, MediaKind.VIDEO);
    }

    /** "For you": best-ranked first (see FeedRanker). */
    @Transactional(readOnly = true)
    public List<VideoResponse> forYou(Long viewerId, int page) {
        List<Video> videos = viewerId == null
                ? videoRepository.findByAuthorBannedAtIsNullOrderByScoreDescCreatedAtDescIdDesc(pageOf(page))
                : videoRepository.rankedFor(viewerId, pageOf(page));
        return toResponses(viewerId, videos);
    }

    /**
     * Counts one view. Your own videos don't count, and watching again within 6 hours counts once,
     * so replays and loops don't inflate the number.
     */
    @Transactional
    public void recordView(Long viewerId, Long videoId) {
        Video video = videoRepository.findWithAuthorById(videoId)
                .filter(v -> !v.getAuthor().isBanned())
                .orElseThrow(() -> new ResourceNotFoundException("Video not found"));
        if (video.getAuthor().getId().equals(viewerId)) return;
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        VideoView last = viewRepository.findById(new VideoView.Key(videoId, viewerId)).orElse(null);
        if (last == null) {
            viewRepository.save(new VideoView(videoId, viewerId, now));
        } else if (last.getViewedAt().plus(VIEW_REPEAT_GAP).isBefore(now)) {
            last.setViewedAt(now);
        } else {
            return;
        }
        videoRepository.addView(videoId);
    }

    /** Newest videos from everyone. */
    @Transactional(readOnly = true)
    public List<VideoResponse> latest(Long viewerId, int page) {
        List<Video> videos = viewerId == null
                ? videoRepository.findByAuthorBannedAtIsNullOrderByCreatedAtDescIdDesc(pageOf(page))
                : videoRepository.latestFor(viewerId, pageOf(page));
        return toResponses(viewerId, videos);
    }

    /** Newest videos from the people the viewer follows. */
    @Transactional(readOnly = true)
    public List<VideoResponse> following(Long viewerId, int page) {
        return toResponses(viewerId, videoRepository.followingFeed(viewerId, pageOf(page)));
    }

    @Transactional(readOnly = true)
    public List<VideoResponse> byUser(Long viewerId, String username, int page) {
        String name = username.trim().toLowerCase(Locale.ROOT);
        if (!userRepository.existsByUsername(name)) {
            throw new ResourceNotFoundException("User not found");
        }
        return toResponses(viewerId,
                videoRepository.findByAuthorUsernameAndAuthorBannedAtIsNullOrderByCreatedAtDescIdDesc(name, pageOf(page)));
    }

    private static PageRequest pageOf(int page) {
        return PageRequest.of(Math.max(page, 0), PAGE_SIZE);
    }

    /** Adds like and comment counts with two grouped queries, not one per video. */
    private List<VideoResponse> toResponses(Long viewerId, List<Video> videos) {
        if (videos.isEmpty()) return List.of();
        List<Long> ids = videos.stream().map(Video::getId).toList();
        Map<Long, Long> likes = countsById(likeRepository.countByVideoIds(ids));
        Map<Long, Long> comments = countsById(commentRepository.countByVideoIds(ids));
        Set<Long> liked = viewerId == null ? Set.of() : new HashSet<>(likeRepository.likedAmong(viewerId, ids));
        return videos.stream()
                .map(v -> toResponse(v, likes.getOrDefault(v.getId(), 0L),
                        comments.getOrDefault(v.getId(), 0L), liked.contains(v.getId())))
                .toList();
    }

    private static Map<Long, Long> countsById(List<Object[]> rows) {
        Map<Long, Long> counts = new HashMap<>();
        for (Object[] row : rows) {
            counts.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
        }
        return counts;
    }

    private VideoResponse toResponse(Video video, long likeCount, long commentCount, boolean likedByMe) {
        return new VideoResponse(
                video.getId(),
                video.getCaption(),
                cloudinary.videoUrl(video.getPublicId()),
                cloudinary.thumbnailUrl(video.getPublicId()),
                video.getDurationSeconds(),
                video.getWidth(),
                video.getHeight(),
                ProfileResponse.from(video.getAuthor()),
                video.getCreatedAt(),
                likeCount,
                commentCount,
                likedByMe,
                video.getViewCount());
    }
}
