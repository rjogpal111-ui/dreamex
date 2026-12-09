package com.rajpolymath.dreamex.user;

import com.rajpolymath.dreamex.common.error.BadRequestException;
import com.rajpolymath.dreamex.common.error.ResourceNotFoundException;
import com.rajpolymath.dreamex.media.CloudinaryService;
import com.rajpolymath.dreamex.media.MediaKind;
import com.rajpolymath.dreamex.moderation.AdminAccess;
import com.rajpolymath.dreamex.safety.BlockRepository;
import com.rajpolymath.dreamex.social.FollowRepository;
import com.rajpolymath.dreamex.video.VideoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class ProfileService {

    private static final int MAX_QUERY_LENGTH = 30;

    private final UserRepository userRepository;
    private final CloudinaryService cloudinary;
    private final FollowRepository followRepository;
    private final VideoRepository videoRepository;
    private final BlockRepository blocks;
    private final AdminAccess adminAccess;

    public ProfileService(UserRepository userRepository, CloudinaryService cloudinary,
                          FollowRepository followRepository, VideoRepository videoRepository,
                          BlockRepository blocks, AdminAccess adminAccess) {
        this.blocks = blocks;
        this.adminAccess = adminAccess;
        this.userRepository = userRepository;
        this.cloudinary = cloudinary;
        this.followRepository = followRepository;
        this.videoRepository = videoRepository;
    }

    /** Use a photo the user uploaded to Cloudinary with an avatar upload ticket. */
    @Transactional
    public UserResponse setAvatar(Long userId, String publicId) {
        String id = publicId == null ? "" : publicId.trim();
        if (!cloudinary.belongsTo(id, MediaKind.AVATAR, userId)) {
            throw new BadRequestException("This photo was not uploaded with your upload ticket");
        }
        User user = load(userId);
        user.setAvatarUrl(cloudinary.avatarUrl(id));
        return toResponse(userRepository.saveAndFlush(user));
    }

    @Transactional
    public UserResponse removeAvatar(Long userId) {
        User user = load(userId);
        user.setAvatarUrl(null);
        return toResponse(userRepository.saveAndFlush(user));
    }

    @Transactional(readOnly = true)
    public UserResponse me(Long userId) {
        return toResponse(load(userId));
    }

    @Transactional
    public UserResponse updateMe(Long userId, UpdateProfileRequest request) {
        User user = load(userId);
        if (request.displayName() != null) {
            String name = request.displayName().trim();
            user.setDisplayName(name.isEmpty() ? user.getUsername() : name);
        }
        if (request.bio() != null) {
            user.setBio(emptyToNull(request.bio()));
        }
        if (request.avatarUrl() != null) {
            user.setAvatarUrl(emptyToNull(request.avatarUrl()));
        }
        return toResponse(userRepository.saveAndFlush(user));
    }

    /** Public profile with follower, following and video counts as seen by the viewer. */
    @Transactional(readOnly = true)
    public ProfileDetailsResponse details(Long viewerId, String username) {
        User user = userRepository.findByUsername(username.trim().toLowerCase(Locale.ROOT))
                .filter(u -> !u.isBanned())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        Long id = user.getId();
        boolean me = id.equals(viewerId);
        return new ProfileDetailsResponse(id, user.getUsername(), user.getDisplayName(), user.getBio(),
                user.getAvatarUrl(), user.getCreatedAt(),
                followRepository.countByFolloweeId(id),
                followRepository.countByFollowerId(id),
                videoRepository.countByAuthorId(id),
                !me && viewerId != null && followRepository.existsByFollowerIdAndFolloweeId(viewerId, id),
                me,
                !me && viewerId != null && blocks.existsByBlockerIdAndBlockedId(viewerId, id));
    }

    @Transactional(readOnly = true)
    public List<ProfileResponse> search(String query) {
        String q = query == null ? "" : query.trim();
        if (q.startsWith("@")) q = q.substring(1);
        if (q.isEmpty()) return List.of();
        if (q.length() > MAX_QUERY_LENGTH) q = q.substring(0, MAX_QUERY_LENGTH);
        return userRepository
                .findTop20ByUsernameStartingWithIgnoreCaseOrDisplayNameStartingWithIgnoreCaseOrderByUsernameAsc(q, q)
                .stream()
                .filter(u -> !u.isBanned())
                .map(ProfileResponse::from)
                .toList();
    }

    private UserResponse toResponse(User user) {
        return UserResponse.from(user, adminAccess.isAdmin(user));
    }

    private User load(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private static String emptyToNull(String value) {
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
