package com.rajpolymath.dreamex.moderation;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** Report review. Only accounts listed in ADMIN_EMAILS may use these; everyone else gets 403. */
@RestController
@RequestMapping("/api/admin")
public class ModerationController {

    private final ModerationService moderation;

    public ModerationController(ModerationService moderation) {
        this.moderation = moderation;
    }

    /** status=open (default, oldest first) or status=closed (newest first). 30 per page. */
    @GetMapping("/reports")
    public List<ReportResponse> reports(@AuthenticationPrincipal Long userId,
                                        @RequestParam(defaultValue = "open") String status,
                                        @RequestParam(defaultValue = "0") int page) {
        return moderation.list(userId, !"closed".equalsIgnoreCase(status), page);
    }

    @GetMapping("/reports/count")
    public Map<String, Long> openCount(@AuthenticationPrincipal Long userId) {
        return Map.of("open", moderation.openCount(userId));
    }

    @PostMapping("/reports/{id}/dismiss")
    public ReportResponse dismiss(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        return moderation.dismiss(userId, id);
    }

    @PostMapping("/reports/{id}/remove-video")
    public ReportResponse removeVideo(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        return moderation.removeVideo(userId, id);
    }

    @PostMapping("/reports/{id}/ban-user")
    public ReportResponse banUser(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        return moderation.banUser(userId, id);
    }

    @PostMapping("/users/{username}/unban")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unban(@AuthenticationPrincipal Long userId, @PathVariable String username) {
        moderation.unban(userId, username);
    }
}
