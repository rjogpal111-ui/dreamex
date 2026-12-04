package com.rajpolymath.dreamex.auth;

import com.rajpolymath.dreamex.common.error.BadRequestException;
import com.rajpolymath.dreamex.common.error.ServiceUnavailableException;
import com.rajpolymath.dreamex.mail.EmailService;
import com.rajpolymath.dreamex.user.User;
import com.rajpolymath.dreamex.user.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HexFormat;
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
    private final SecureRandom random = new SecureRandom();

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
        String code = String.format("%06d", random.nextInt(1_000_000));
        resets.deleteAllForUser(user.getId());
        resets.save(new PasswordReset(user.getId(), hash(user.getId(), code),
                now().plus(CODE_LIFETIME)));
        email.send(user.getEmail(), "Your Dreamex password reset code: " + code, """
                <p>Hi %s,</p>
                <p>Your Dreamex password reset code is:</p>
                <p style="font-size:28px;font-weight:bold;letter-spacing:4px">%s</p>
                <p>It works for 15 minutes. If you did not ask for this, you can ignore this email.</p>
                """.formatted(escape(user.getUsername()), code));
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
        String given = code == null ? "" : code.trim();
        if (!MessageDigest.isEqual(hash(user.getId(), given).getBytes(StandardCharsets.UTF_8),
                reset.getCodeHash().getBytes(StandardCharsets.UTF_8))) {
            reset.countAttempt();
            resets.save(reset);
            throw new BadRequestException(WRONG_CODE);
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        users.save(user);
        resets.deleteAllForUser(user.getId());
    }

    private static String hash(Long userId, String code) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest((userId + ":" + code).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static LocalDateTime now() {
        return LocalDateTime.now(ZoneOffset.UTC);
    }

    private static String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
