package com.rajpolymath.dreamex.inbox;

import com.rajpolymath.dreamex.common.error.BadRequestException;
import com.rajpolymath.dreamex.common.error.ForbiddenException;
import com.rajpolymath.dreamex.push.PushService;
import com.rajpolymath.dreamex.safety.BlockRepository;
import com.rajpolymath.dreamex.common.error.ResourceNotFoundException;
import com.rajpolymath.dreamex.user.ProfileResponse;
import com.rajpolymath.dreamex.user.User;
import com.rajpolymath.dreamex.user.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class MessageService {

    private static final int THREAD_PAGE_SIZE = 50;
    /** How far back to look when building the conversation list. */
    private static final int RECENT_LIMIT = 500;

    private final MessageRepository messages;
    private final UserRepository users;
    private final BlockRepository blocks;
    private final PushService push;

    public MessageService(MessageRepository messages, UserRepository users, BlockRepository blocks,
                          PushService push) {
        this.messages = messages;
        this.users = users;
        this.blocks = blocks;
        this.push = push;
    }

    @Transactional
    public MessageResponse send(Long senderId, String username, String body) {
        User other = requireUser(username);
        if (other.getId().equals(senderId)) {
            throw new BadRequestException("You cannot message yourself");
        }
        if (blocks.eitherBlocked(senderId, other.getId())) {
            throw new ForbiddenException("You cannot message this person");
        }
        Message saved = messages.saveAndFlush(new Message(senderId, other.getId(), body.trim()));
        String sender = users.findById(senderId).map(User::getUsername).orElse("someone");
        String preview = saved.getBody().length() > 120 ? saved.getBody().substring(0, 117) + "..." : saved.getBody();
        push.notifyUser(other.getId(), "@" + sender, preview, Map.of("type", "MESSAGE", "username", sender));
        return MessageResponse.of(saved, senderId);
    }

    /** Messages with one person, newest first. Opening the chat marks their messages as read. */
    @Transactional
    public List<MessageResponse> thread(Long me, String username, Long beforeId) {
        User other = requireUser(username);
        messages.markRead(me, other.getId(), LocalDateTime.now(ZoneOffset.UTC));
        long before = beforeId == null ? Long.MAX_VALUE : beforeId;
        return messages.thread(me, other.getId(), before, PageRequest.of(0, THREAD_PAGE_SIZE))
                .stream().map(m -> MessageResponse.of(m, me)).toList();
    }

    /** One row per person you have chatted with, most recent first. */
    @Transactional(readOnly = true)
    public List<ConversationResponse> conversations(Long me) {
        Map<Long, Message> latestByOther = new LinkedHashMap<>();
        for (Message m : messages.recentInvolving(me, PageRequest.of(0, RECENT_LIMIT))) {
            Long other = m.getSenderId().equals(me) ? m.getRecipientId() : m.getSenderId();
            latestByOther.putIfAbsent(other, m);
        }
        if (latestByOther.isEmpty()) return List.of();

        Map<Long, User> people = users.findAllById(latestByOther.keySet()).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
        Map<Long, Long> unread = new HashMap<>();
        for (Object[] row : messages.unreadBySender(me)) {
            unread.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
        }

        List<ConversationResponse> result = new ArrayList<>();
        latestByOther.forEach((otherId, last) -> {
            User other = people.get(otherId);
            if (other == null) return;
            result.add(new ConversationResponse(ProfileResponse.from(other), last.getBody(),
                    last.getSenderId().equals(me), last.getCreatedAt(), unread.getOrDefault(otherId, 0L)));
        });
        return result;
    }

    @Transactional(readOnly = true)
    public long unreadCount(Long me) {
        return messages.countByRecipientIdAndReadAtIsNull(me);
    }

    private User requireUser(String username) {
        return users.findByUsername(username.trim().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }
}
