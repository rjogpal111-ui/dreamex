package com.rajpolymath.dreamex.inbox;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class InboxController {

    private final NotificationService notifications;
    private final MessageService messages;

    public InboxController(NotificationService notifications, MessageService messages) {
        this.notifications = notifications;
        this.messages = messages;
    }

    /** Numbers for the red badge on the Inbox tab. */
    @GetMapping("/api/inbox/unread")
    public UnreadCounts unread(@AuthenticationPrincipal Long userId) {
        return new UnreadCounts(notifications.unreadCount(userId), messages.unreadCount(userId));
    }

    /** Likes, comments and new followers, newest first, 30 per page. */
    @GetMapping("/api/notifications")
    public List<NotificationResponse> notifications(@AuthenticationPrincipal Long userId,
                                                    @RequestParam(defaultValue = "0") int page) {
        return notifications.list(userId, page);
    }

    @PostMapping("/api/notifications/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void readAll(@AuthenticationPrincipal Long userId) {
        notifications.markAllRead(userId);
    }

    @GetMapping("/api/messages")
    public List<ConversationResponse> conversations(@AuthenticationPrincipal Long userId) {
        return messages.conversations(userId);
    }

    /** Chat with one person, newest first, 50 at a time. Pass before=<message id> for older ones. */
    @GetMapping("/api/messages/{username}")
    public List<MessageResponse> thread(@AuthenticationPrincipal Long userId, @PathVariable String username,
                                        @RequestParam(required = false) Long before) {
        return messages.thread(userId, username, before);
    }

    @PostMapping("/api/messages/{username}")
    @ResponseStatus(HttpStatus.CREATED)
    public MessageResponse send(@AuthenticationPrincipal Long userId, @PathVariable String username,
                                @Valid @RequestBody SendMessageRequest request) {
        return messages.send(userId, username, request.body());
    }
}
