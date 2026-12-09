package com.rajpolymath.dreamex.video;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class VideoController {

    private final VideoService videoService;

    public VideoController(VideoService videoService) {
        this.videoService = videoService;
    }

    /** Post a video that was already uploaded to Cloudinary with an upload ticket. */
    @PostMapping("/api/videos")
    @ResponseStatus(HttpStatus.CREATED)
    public VideoResponse create(@AuthenticationPrincipal Long userId,
                                @Valid @RequestBody CreateVideoRequest request) {
        return videoService.create(userId, request);
    }

    /** Delete one of your own videos. */
    @DeleteMapping("/api/videos/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        videoService.delete(userId, id);
    }

    /**
     * Videos from everyone, 20 per page. sort=top (default) is the ranked "For you" feed;
     * sort=new is newest first.
     */
    @GetMapping("/api/videos")
    public List<VideoResponse> feed(@AuthenticationPrincipal Long userId,
                                    @RequestParam(defaultValue = "top") String sort,
                                    @RequestParam(defaultValue = "0") int page) {
        return "new".equalsIgnoreCase(sort) ? videoService.latest(userId, page) : videoService.forYou(userId, page);
    }

    /** The app calls this once a video has played for a moment. */
    @PostMapping("/api/videos/{id}/view")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void view(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        videoService.recordView(userId, id);
    }

    /** Newest videos from people you follow, 20 per page. */
    @GetMapping("/api/videos/following")
    public List<VideoResponse> following(@AuthenticationPrincipal Long userId,
                                         @RequestParam(defaultValue = "0") int page) {
        return videoService.following(userId, page);
    }

    @GetMapping("/api/videos/{id}")
    public VideoResponse get(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        return videoService.get(userId, id);
    }

    /** One person's videos, newest first, 20 per page. */
    @GetMapping("/api/users/{username}/videos")
    public List<VideoResponse> byUser(@AuthenticationPrincipal Long userId, @PathVariable String username,
                                      @RequestParam(defaultValue = "0") int page) {
        return videoService.byUser(userId, username, page);
    }
}
