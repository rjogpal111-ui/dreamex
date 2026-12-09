package com.rajpolymath.dreamex.moderation;

import com.rajpolymath.dreamex.common.error.ForbiddenException;
import com.rajpolymath.dreamex.common.error.ResourceNotFoundException;
import com.rajpolymath.dreamex.user.User;
import com.rajpolymath.dreamex.user.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Who may review reports. Set ADMIN_EMAILS on the server to a comma-separated list of account emails.
 * Nobody is an admin when it is empty.
 */
@Component
public class AdminAccess {

    private final Set<String> adminEmails;
    private final UserRepository users;

    public AdminAccess(@Value("${dreamex.admin-emails:}") String adminEmails, UserRepository users) {
        this.adminEmails = Arrays.stream(adminEmails == null ? new String[0] : adminEmails.split(","))
                .map(e -> e.trim().toLowerCase(Locale.ROOT))
                .filter(e -> !e.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
        this.users = users;
    }

    public boolean isAdmin(User user) {
        return user != null && user.isEmailVerified() && adminEmails.contains(user.getEmail());
    }

    /** The admin's account, or 403 for anyone else. */
    public User requireAdmin(Long userId) {
        User user = users.findById(userId).orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (!isAdmin(user)) throw new ForbiddenException("Only moderators can do this");
        return user;
    }
}
