package com.rajpolymath.dreamex.video;

import com.rajpolymath.dreamex.common.error.BadRequestException;
import com.rajpolymath.dreamex.common.error.ConflictException;
import com.rajpolymath.dreamex.common.error.ForbiddenException;
import com.rajpolymath.dreamex.common.error.ResourceNotFoundException;
import com.rajpolymath.dreamex.media.CloudinaryService;
import com.rajpolymath.dreamex.media.MediaKind;
import com.rajpolymath.dreamex.user.ProfileResponse;
import com.rajpolymath.dreamex.user.User;
import com.rajpolymath.dreamex.user.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class VideoService {

    static final int PAGE_SIZE = 20;

    private final VideoRepository videoRepository;
    private final UserRepository userRepository;
    private final CloudinaryService cloudinary;

    public VideoService(VideoRepository videoRepository, UserRepository userRepository,
                        CloudinaryService cloudinary) {
        this.videoRepository = videoRepository;
        this.userRepository = userRepository;
        this.cloudinary = cloudinary;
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
        return toResponse(video);
    }

    @Transactional(readOnly = true)
    public VideoResponse get(Long id) {
        return videoRepository.findWithAuthorById(id)
                .map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Video not found"));
    }

    /** Only the person who posted a video can delete it. */
    @Transactional
    public void delete(Long userId, Long videoId) {
        Video video = videoRepository.findWithAuthorById(videoId)
                .orElseThrow(() -> new ResourceNotFoundException("Video not found"));
        if (!video.getAuthor().getId().equals(userId)) {
            throw new ForbiddenException("You can only delete your own videos");
        }
        String publicId = video.getPublicId();
        videoRepository.delete(video);
        videoRepository.flush();
        cloudinary.delete(publicId, MediaKind.VIDEO);
    }

    /** Newest videos from everyone. */
    @Transactional(readOnly = true)
    public List<VideoResponse> latest(int page) {
        return videoRepository.findAllByOrderByCreatedAtDescIdDesc(pageOf(page))
                .stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<VideoResponse> byUser(String username, int page) {
        String name = username.trim().toLowerCase(Locale.ROOT);
        if (!userRepository.existsByUsername(name)) {
            throw new ResourceNotFoundException("User not found");
        }
        return videoRepository.findByAuthorUsernameOrderByCreatedAtDescIdDesc(name, pageOf(page))
                .stream().map(this::toResponse).toList();
    }

    private static PageRequest pageOf(int page) {
        return PageRequest.of(Math.max(page, 0), PAGE_SIZE);
    }

    private VideoResponse toResponse(Video video) {
        return new VideoResponse(
                video.getId(),
                video.getCaption(),
                cloudinary.videoUrl(video.getPublicId()),
                cloudinary.thumbnailUrl(video.getPublicId()),
                video.getDurationSeconds(),
                video.getWidth(),
                video.getHeight(),
                ProfileResponse.from(video.getAuthor()),
                video.getCreatedAt());
    }
}
