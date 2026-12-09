package com.rajpolymath.dreamex.auth;

import com.rajpolymath.dreamex.common.error.BadRequestException;
import com.rajpolymath.dreamex.common.error.ServiceUnavailableException;
import com.rajpolymath.dreamex.mail.EmailService;
import com.rajpolymath.dreamex.user.User;
import com.rajpolymath.dreamex.user.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.Optional;

@Service
public class PasswordResetService {

    static final Duration CODE_LIFETIME = Duration.ofMinutes(15);
    static final int MAX_ATTEMPTS = 5;
    private static final String WRONG_CODE = "The code is wrong or has expired. Ask for a new one.";

    private final UserRepository users;
    private final PasswordResetRepository resets;
    private final PasswordEncoder passwordEncoder;
    private final EmailService email;

    public PasswordResetService(UserRepository users, PasswordResetRepository resets,
                                PasswordEncoder passwordEncoder, EmailService email) {
        this.users = users;
        this.resets = resets;
        this.passwordEncoder = passwordEncoder;
        this.email = email;
    }

    /**
     * Emails a 6-digit code. Behaves the same whether or not the email has an account,
     * so nobody can use this to find out who is registered.
     */
    @Transactional
    public void requestCode(String rawEmail) {
        if (!email.isConfigured()) {
            throw new ServiceUnavailableException("Password reset by email is not set up on this server yet");
        }
        Optional<User> found = users.findByEmail(normalize(rawEmail));
        if (found.isEmpty()) return;
        User user = found.get();
        String code = OneTimeCode.generate();
        resets.deleteAllForUser(user.getId());
        resets.save(new PasswordReset(user.getId(), OneTimeCode.hash(user.getId(), code),
                now().plus(CODE_LIFETIME)));
        email.send(user.getEmail(), "Your Dreamex password reset code: " + code, """
                <p>Hi %s,</p>
                <p>Your Dreamex password reset code is:</p>
                <p style="font-size:28px;font-weight:bold;letter-spacing:4px">%s</p>
                <p>It works for 15 minutes. If you did not ask for this, you can ignore this email.</p>
                """.formatted(OneTimeCode.escapeHtml(user.getUsername()), code));
    }

    @Transactional(noRollbackFor = BadRequestException.class)
    public void resetPassword(String rawEmail, String code, String newPassword) {
        User user = users.findByEmail(normalize(rawEmail)).orElseThrow(() -> new BadRequestException(WRONG_CODE));
        PasswordReset reset = resets.findFirstByUserIdOrderByIdDesc(user.getId())
                .orElseThrow(() -> new BadRequestException(WRONG_CODE));
        if (reset.getExpiresAt().isBefore(now()) || reset.getAttempts() >= MAX_ATTEMPTS) {
            resets.deleteAllForUser(user.getId());
            throw new BadRequestException(WRONG_CODE);
        }
        if (!OneTimeCode.matches(user.getId(), code, reset.getCodeHash())) {
            reset.countAttempt();
            resets.save(reset);
            throw new BadRequestException(WRONG_CODE);
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setEmailVerified(true); // the code reached their inbox, so the email is theirs
        users.save(user);
        resets.deleteAllForUser(user.getId());
    }

    private static LocalDateTime now() {
        return LocalDateTime.now(ZoneOffset.UTC);
    }

    private static String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
