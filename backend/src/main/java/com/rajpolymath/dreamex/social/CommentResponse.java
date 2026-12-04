package com.rajpolymath.dreamex.social;

import com.rajpolymath.dreamex.user.ProfileResponse;

import java.time.LocalDateTime;

public record CommentResponse(Long id, Long videoId, String body, ProfileResponse author, LocalDateTime createdAt) {

    public static CommentResponse from(Comment comment) {
        return new CommentResponse(comment.getId(), comment.getVideoId(), comment.getBody(),
                ProfileResponse.from(comment.getAuthor()), comment.getCreatedAt());
    }
}
