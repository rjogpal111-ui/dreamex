package com.rajpolymath.dreamex.safety;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SafetyController {

    private final SafetyService safety;

    public SafetyController(SafetyService safety) {
        this.safety = safety;
    }

    /** Hide this person's videos and comments from you, and stop messages both ways. */
    @PutMapping("/api/users/{username}/block")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void block(@AuthenticationPrincipal Long userId, @PathVariable String username) {
        safety.block(userId, username);
    }

    @DeleteMapping("/api/users/{username}/block")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unblock(@AuthenticationPrincipal Long userId, @PathVariable String username) {
        safety.unblock(userId, username);
    }

    @PostMapping("/api/reports")
    @ResponseStatus(HttpStatus.CREATED)
    public void report(@AuthenticationPrincipal Long userId, @Valid @RequestBody ReportRequest request) {
        safety.report(userId, request);
    }
}
