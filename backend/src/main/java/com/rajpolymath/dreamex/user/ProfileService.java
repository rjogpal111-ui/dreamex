package com.rajpolymath.dreamex.user;

import com.rajpolymath.dreamex.common.error.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class ProfileService {

    private static final int MAX_QUERY_LENGTH = 30;

    private final UserRepository userRepository;

    public ProfileService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public UserResponse me(Long userId) {
        return UserResponse.from(load(userId));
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
        return UserResponse.from(userRepository.saveAndFlush(user));
    }

    @Transactional(readOnly = true)
    public ProfileResponse byUsername(String username) {
        return userRepository.findByUsername(username.trim().toLowerCase(Locale.ROOT))
                .map(ProfileResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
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
                .map(ProfileResponse::from)
                .toList();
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
