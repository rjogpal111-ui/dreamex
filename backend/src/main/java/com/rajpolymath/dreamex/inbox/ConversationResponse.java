package com.rajpolymath.dreamex.inbox;

import com.rajpolymath.dreamex.user.ProfileResponse;

import java.time.LocalDateTime;

public record ConversationResponse(ProfileResponse with, String lastMessage, boolean lastFromMe,
                                   LocalDateTime lastAt, long unreadCount) {
}
