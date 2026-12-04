package com.rajpolymath.dreamex.social;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class EngagementController {

    private final EngagementService engagement;

    public EngagementController(EngagementService engagement) {
        this.engagement = engagement;
    }

    @PutMapping("/api/videos/{id}/like")
    public LikeStatus like(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        return engagement.like(userId, id);
    }

    @DeleteMapping("/api/videos/{id}/like")
    public LikeStatus unlike(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        return engagement.unlike(userId, id);
    }

    /** Newest comments first, 30 per page. */
    @GetMapping("/api/videos/{id}/comments")
    public List<CommentResponse> comments(@AuthenticationPrincipal Long userId, @PathVariable Long id,
                                          @RequestParam(defaultValue = "0") int page) {
        return engagement.comments(userId, id, page);
    }

    @PostMapping("/api/videos/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public CommentResponse addComment(@AuthenticationPrincipal Long userId, @PathVariable Long id,
                                      @Valid @RequestBody CreateCommentRequest request) {
        return engagement.addComment(userId, id, request.body());
    }

    @DeleteMapping("/api/comments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteComment(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        engagement.deleteComment(userId, id);
    }

    @PutMapping("/api/users/{username}/follow")
    public FollowStatus follow(@AuthenticationPrincipal Long userId, @PathVariable String username) {
        return engagement.follow(userId, username);
    }

    @DeleteMapping("/api/users/{username}/follow")
    public FollowStatus unfollow(@AuthenticationPrincipal Long userId, @PathVariable String username) {
        return engagement.unfollow(userId, username);
    }
}
