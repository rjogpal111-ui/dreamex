package com.rajpolymath.dreamex.user;

import com.rajpolymath.dreamex.auth.InvalidCredentialsException;
import com.rajpolymath.dreamex.common.error.ResourceNotFoundException;
import com.rajpolymath.dreamex.media.CloudinaryService;
import com.rajpolymath.dreamex.media.MediaKind;
import com.rajpolymath.dreamex.video.Video;
import com.rajpolymath.dreamex.video.VideoRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AccountService {

    private final UserRepository users;
    private final VideoRepository videos;
    private final PasswordEncoder passwordEncoder;
    private final CloudinaryService cloudinary;

    public AccountService(UserRepository users, VideoRepository videos, PasswordEncoder passwordEncoder,
                          CloudinaryService cloudinary) {
        this.users = users;
        this.videos = videos;
        this.passwordEncoder = passwordEncoder;
        this.cloudinary = cloudinary;
    }

    @Transactional
    public void changePassword(Long userId, String currentPassword, String newPassword) {
        User user = load(userId);
        checkPassword(user, currentPassword);
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        users.save(user);
    }

    /**
     * Deletes the account for good: videos (and their files), likes, comments, follows,
     * notifications and messages all go with it.
     */
    @Transactional
    public void deleteAccount(Long userId, String password) {
        User user = load(userId);
        checkPassword(user, password);
        List<Video> own = videos.findByAuthorId(userId);
        List<String> files = own.stream().map(Video::getPublicId).toList();
        videos.deleteAll(own);
        videos.flush();
        users.delete(user);
        users.flush();
        files.forEach(f -> cloudinary.delete(f, MediaKind.VIDEO));
    }

    private void checkPassword(User user, String password) {
        if (password == null || !passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new InvalidCredentialsException("Your password is not correct");
        }
    }

    private User load(Long userId) {
        return users.findById(userId).orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }
}
