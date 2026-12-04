package com.rajpolymath.dreamex.social;

import com.rajpolymath.dreamex.common.error.BadRequestException;
import com.rajpolymath.dreamex.common.error.ForbiddenException;
import com.rajpolymath.dreamex.common.error.ResourceNotFoundException;
import com.rajpolymath.dreamex.inbox.NotificationService;
import com.rajpolymath.dreamex.safety.BlockRepository;
import com.rajpolymath.dreamex.user.User;
import com.rajpolymath.dreamex.user.UserRepository;
import com.rajpolymath.dreamex.video.Video;
import com.rajpolymath.dreamex.video.VideoRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/** Likes, comments and follows. */
@Service
public class EngagementService {

    private static final int COMMENT_PAGE_SIZE = 30;

    private final VideoRepository videoRepository;
    private final UserRepository userRepository;
    private final VideoLikeRepository likeRepository;
    private final CommentRepository commentRepository;
    private final FollowRepository followRepository;
    private final NotificationService notifications;
    private final BlockRepository blocks;

    public EngagementService(VideoRepository videoRepository, UserRepository userRepository,
                             VideoLikeRepository likeRepository, CommentRepository commentRepository,
                             FollowRepository followRepository, NotificationService notifications,
                             BlockRepository blocks) {
        this.notifications = notifications;
        this.blocks = blocks;
        this.videoRepository = videoRepository;
        this.userRepository = userRepository;
        this.likeRepository = likeRepository;
        this.commentRepository = commentRepository;
        this.followRepository = followRepository;
    }

    // ---- likes ----

    @Transactional
    public LikeStatus like(Long userId, Long videoId) {
        Video video = requireVideo(videoId);
        if (!likeRepository.existsByUserIdAndVideoId(userId, videoId)) {
            likeRepository.saveAndFlush(new VideoLike(userId, videoId));
            notifications.liked(requireUserById(userId), video);
        }
        return new LikeStatus(true, likeRepository.countByVideoId(videoId));
    }

    @Transactional
    public LikeStatus unlike(Long userId, Long videoId) {
        requireVideo(videoId);
        likeRepository.deleteLike(userId, videoId);
        return new LikeStatus(false, likeRepository.countByVideoId(videoId));
    }

    // ---- comments ----

    @Transactional(readOnly = true)
    public List<CommentResponse> comments(Long viewerId, Long videoId, int page) {
        requireVideo(videoId);
        java.util.Set<Long> hidden = viewerId == null ? java.util.Set.of()
                : new java.util.HashSet<>(blocks.blockedBy(viewerId));
        return commentRepository.findByVideoIdOrderByCreatedAtDescIdDesc(
                        videoId, PageRequest.of(Math.max(page, 0), COMMENT_PAGE_SIZE))
                .stream()
                .filter(c -> !hidden.contains(c.getAuthor().getId()))
                .map(CommentResponse::from).toList();
    }

    @Transactional
    public CommentResponse addComment(Long userId, Long videoId, String body) {
        Video video = requireVideo(videoId);
        User author = requireUserById(userId);
        Comment saved = commentRepository.saveAndFlush(new Comment(videoId, author, body.trim()));
        notifications.commented(author, video, saved.getBody());
        return CommentResponse.from(saved);
    }

    /** The comment's writer or the video's owner may delete a comment. */
    @Transactional
    public void deleteComment(Long userId, Long commentId) {
        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment not found"));
        Video video = requireVideo(comment.getVideoId());
        boolean isWriter = comment.getAuthor().getId().equals(userId);
        boolean isVideoOwner = video.getAuthor().getId().equals(userId);
        if (!isWriter && !isVideoOwner) {
            throw new ForbiddenException("You can only delete your own comments or comments on your videos");
        }
        commentRepository.delete(comment);
    }

    // ---- follows ----

    @Transactional
    public FollowStatus follow(Long userId, String username) {
        User target = requireUser(username);
        if (target.getId().equals(userId)) {
            throw new BadRequestException("You cannot follow yourself");
        }
        if (blocks.eitherBlocked(userId, target.getId())) {
            throw new ForbiddenException("You cannot follow this person");
        }
        if (!followRepository.existsByFollowerIdAndFolloweeId(userId, target.getId())) {
            followRepository.saveAndFlush(new Follow(userId, target.getId()));
            notifications.followed(requireUserById(userId), target);
        }
        return new FollowStatus(true, followRepository.countByFolloweeId(target.getId()));
    }

    @Transactional
    public FollowStatus unfollow(Long userId, String username) {
        User target = requireUser(username);
        followRepository.deleteFollow(userId, target.getId());
        return new FollowStatus(false, followRepository.countByFolloweeId(target.getId()));
    }

    private Video requireVideo(Long videoId) {
        return videoRepository.findWithAuthorById(videoId)
                .orElseThrow(() -> new ResourceNotFoundException("Video not found"));
    }

    private User requireUserById(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private User requireUser(String username) {
        return userRepository.findByUsername(username.trim().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }
}
