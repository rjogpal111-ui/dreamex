package com.rajpolymath.dreamex.auth;

import com.rajpolymath.dreamex.common.error.BadRequestException;
import com.rajpolymath.dreamex.common.error.ResourceNotFoundException;
import com.rajpolymath.dreamex.common.error.ServiceUnavailableException;
import com.rajpolymath.dreamex.mail.EmailService;
import com.rajpolymath.dreamex.user.User;
import com.rajpolymath.dreamex.user.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

/**
 * New accounts confirm their email with a 6-digit code before they can post, comment, follow or message.
 * Only switched on when the server can send email (BREVO_API_KEY and MAIL_FROM), so local setups still work.
 */
@Service
public class EmailVerificationService {

    static final Duration CODE_LIFETIME = Duration.ofHours(24);
    static final Duration RESEND_WAIT = Duration.ofSeconds(60);
    static final int MAX_ATTEMPTS = 5;
    private static final String WRONG_CODE = "The code is wrong or has expired. Ask for a new one.";

    private final UserRepository users;
    private final EmailVerificationRepository codes;
    private final EmailService email;
    private final boolean required;

    public EmailVerificationService(UserRepository users, EmailVerificationRepository codes, EmailService email,
                                    @Value("${dreamex.mail.require-verification:true}") boolean required) {
        this.users = users;
        this.codes = codes;
        this.email = email;
        this.required = required;
    }

    /** True when new accounts must confirm their email. */
    public boolean isRequired() {
        return required && email.isConfigured();
    }

    /** Called right after sign-up. Sends the first code, or marks the email confirmed when checks are off. */
    @Transactional
    public void start(User user) {
        boolean required = isRequired();
        user.setEmailVerified(!required);
        users.save(user);
        if (required) sendNewCode(user);
    }

    /** Sends a fresh code. At most one a minute. */
    @Transactional
    public void resend(Long userId) {
        User user = load(userId);
        if (user.isEmailVerified()) return;
        if (!email.isConfigured()) {
            throw new ServiceUnavailableException("Email is not set up on this server yet");
        }
        codes.findFirstByUserIdOrderByIdDesc(userId).ifPresent(last -> {
            if (last.getCreatedAt().plus(RESEND_WAIT).isAfter(now())) {
                throw new BadRequestException("A code was just sent. Wait a minute before asking for another one.");
            }
        });
        sendNewCode(user);
    }

    /** Checks the code. 5 wrong tries or 24 hours and the code stops working. */
    @Transactional(noRollbackFor = BadRequestException.class)
    public User verify(Long userId, String code) {
        User user = load(userId);
        if (user.isEmailVerified()) return user;
        EmailVerification pending = codes.findFirstByUserIdOrderByIdDesc(userId)
                .orElseThrow(() -> new BadRequestException(WRONG_CODE));
        if (pending.getExpiresAt().isBefore(now()) || pending.getAttempts() >= MAX_ATTEMPTS) {
            codes.deleteAllForUser(userId);
            throw new BadRequestException(WRONG_CODE);
        }
        if (!OneTimeCode.matches(userId, code, pending.getCodeHash())) {
            pending.countAttempt();
            codes.save(pending);
            throw new BadRequestException(WRONG_CODE);
        }
        user.setEmailVerified(true);
        codes.deleteAllForUser(userId);
        return users.saveAndFlush(user);
    }

    private void sendNewCode(User user) {
        String code = OneTimeCode.generate();
        codes.deleteAllForUser(user.getId());
        codes.save(new EmailVerification(user.getId(), OneTimeCode.hash(user.getId(), code),
                now().plus(CODE_LIFETIME)));
        email.send(user.getEmail(), "Your Dreamex confirmation code: " + code, """
                <p>Hi %s,</p>
                <p>Welcome to Dreamex! Type this code in the app to confirm your email:</p>
                <p style="font-size:28px;font-weight:bold;letter-spacing:4px">%s</p>
                <p>It works for 24 hours. If you did not sign up for Dreamex, you can ignore this email.</p>
                """.formatted(OneTimeCode.escapeHtml(user.getUsername()), code));
    }

    private User load(Long userId) {
        return users.findById(userId).orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private static LocalDateTime now() {
        return LocalDateTime.now(ZoneOffset.UTC);
    }
}
