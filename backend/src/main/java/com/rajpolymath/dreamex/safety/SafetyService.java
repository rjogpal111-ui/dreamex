package com.rajpolymath.dreamex.safety;

import com.rajpolymath.dreamex.common.error.BadRequestException;
import com.rajpolymath.dreamex.common.error.ResourceNotFoundException;
import com.rajpolymath.dreamex.social.FollowRepository;
import com.rajpolymath.dreamex.user.User;
import com.rajpolymath.dreamex.user.UserRepository;
import com.rajpolymath.dreamex.video.VideoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class SafetyService {

    private final BlockRepository blocks;
    private final ReportRepository reports;
    private final UserRepository users;
    private final VideoRepository videos;
    private final FollowRepository follows;

    public SafetyService(BlockRepository blocks, ReportRepository reports, UserRepository users,
                         VideoRepository videos, FollowRepository follows) {
        this.blocks = blocks;
        this.reports = reports;
        this.users = users;
        this.videos = videos;
        this.follows = follows;
    }

    /** Blocking also removes follows in both directions. */
    @Transactional
    public void block(Long me, String username) {
        User target = requireUser(username);
        if (target.getId().equals(me)) throw new BadRequestException("You cannot block yourself");
        if (!blocks.existsByBlockerIdAndBlockedId(me, target.getId())) {
            blocks.saveAndFlush(new Block(me, target.getId()));
        }
        follows.deleteFollow(me, target.getId());
        follows.deleteFollow(target.getId(), me);
    }

    @Transactional
    public void unblock(Long me, String username) {
        blocks.unblock(me, requireUser(username).getId());
    }

    @Transactional
    public void report(Long me, ReportRequest request) {
        Long videoId = request.videoId();
        Long userId = null;
        if (videoId != null && !videos.existsById(videoId)) {
            throw new ResourceNotFoundException("Video not found");
        }
        if (request.username() != null && !request.username().isBlank()) {
            userId = requireUser(request.username()).getId();
        }
        if (videoId == null && userId == null) {
            throw new BadRequestException("Say which video or user you are reporting");
        }
        reports.save(new Report(me, videoId, userId, request.reason().trim()));
    }

    private User requireUser(String username) {
        return users.findByUsername(username.trim().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }
}
