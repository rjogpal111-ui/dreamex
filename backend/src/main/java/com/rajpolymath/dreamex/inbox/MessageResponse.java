package com.rajpolymath.dreamex.inbox;

import java.time.LocalDateTime;

public record MessageResponse(Long id, String body, boolean fromMe, boolean read, LocalDateTime createdAt) {

    static MessageResponse of(Message m, Long viewerId) {
        return new MessageResponse(m.getId(), m.getBody(), m.getSenderId().equals(viewerId),
                m.getReadAt() != null, m.getCreatedAt());
    }
}
