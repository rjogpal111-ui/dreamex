package com.rajpolymath.dreamex.inbox;

import com.rajpolymath.dreamex.media.CloudinaryService;
import com.rajpolymath.dreamex.push.PushService;
import com.rajpolymath.dreamex.user.ProfileResponse;
import com.rajpolymath.dreamex.user.User;
import com.rajpolymath.dreamex.video.Video;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

@Service
public class NotificationService {

    private static final int PAGE_SIZE = 30;

    private final NotificationRepository repository;
    private final CloudinaryService cloudinary;
    private final PushService push;

    public NotificationService(NotificationRepository repository, CloudinaryService cloudinary, PushService push) {
        this.repository = repository;
        this.cloudinary = cloudinary;
        this.push = push;
    }

    /** "actor liked your video". Only once per person per video, and never for your own video. */
    @Transactional
    public void liked(User actor, Video video) {
        Long owner = video.getAuthor().getId();
        if (owner.equals(actor.getId())) return;
        if (repository.existsByRecipientIdAndActorIdAndTypeAndVideoId(owner, actor.getId(), Notification.LIKE,
                video.getId())) return;
        repository.save(new Notification(owner, actor, Notification.LIKE, video, null));
        push.notifyUser(owner, "New like", "@" + actor.getUsername() + " liked your video",
                Map.of("type", Notification.LIKE, "videoId", String.valueOf(video.getId())));
    }

    @Transactional
    public void commented(User actor, Video video, String body) {
        Long owner = video.getAuthor().getId();
        if (owner.equals(actor.getId())) return;
        String preview = body.length() > 200 ? body.substring(0, 197) + "..." : body;
        repository.save(new Notification(owner, actor, Notification.COMMENT, video, preview));
        push.notifyUser(owner, "New comment", "@" + actor.getUsername() + ": " + preview,
                Map.of("type", Notification.COMMENT, "videoId", String.valueOf(video.getId())));
    }

    /** "actor started following you". Only once per person, even after unfollow and follow again. */
    @Transactional
    public void followed(User actor, User target) {
        if (repository.existsByRecipientIdAndActorIdAndType(target.getId(), actor.getId(), Notification.FOLLOW)) return;
        repository.save(new Notification(target.getId(), actor, Notification.FOLLOW, null, null));
        push.notifyUser(target.getId(), "New follower", "@" + actor.getUsername() + " started following you",
                Map.of("type", Notification.FOLLOW, "username", actor.getUsername()));
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> list(Long userId, int page) {
        return repository.findByRecipientIdOrderByCreatedAtDescIdDesc(userId,
                        PageRequest.of(Math.max(page, 0), PAGE_SIZE))
                .stream()
                .map(n -> new NotificationResponse(
                        n.getId(),
                        n.getType(),
                        ProfileResponse.from(n.getActor()),
                        n.getVideo() == null ? null : n.getVideo().getId(),
                        n.getVideo() == null ? null : cloudinary.thumbnailUrl(n.getVideo().getPublicId()),
                        n.getText(),
                        n.getReadAt() != null,
                        n.getCreatedAt()))
                .toList();
    }

    @Transactional(readOnly = true)
    public long unreadCount(Long userId) {
        return repository.countByRecipientIdAndReadAtIsNull(userId);
    }

    @Transactional
    public void markAllRead(Long userId) {
        repository.markAllRead(userId, LocalDateTime.now(ZoneOffset.UTC));
    }
}
