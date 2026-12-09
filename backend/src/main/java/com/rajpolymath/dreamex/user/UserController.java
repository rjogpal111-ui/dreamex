package com.rajpolymath.dreamex.user;

import com.rajpolymath.dreamex.auth.EmailVerificationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final ProfileService profileService;
    private final AccountService accountService;
    private final EmailVerificationService verification;

    public UserController(ProfileService profileService, AccountService accountService,
                          EmailVerificationService verification) {
        this.profileService = profileService;
        this.accountService = accountService;
        this.verification = verification;
    }

    public record VerifyEmailRequest(
            @NotBlank @Size(min = 6, max = 6, message = "must be the 6-digit code") String code) {
    }

    /** Confirms the email with the 6-digit code sent at sign-up. Returns the updated account. */
    @PostMapping("/me/verify-email")
    public UserResponse verifyEmail(@AuthenticationPrincipal Long userId,
                                    @Valid @RequestBody VerifyEmailRequest request) {
        verification.verify(userId, request.code());
        return profileService.me(userId);
    }

    /** Emails a new confirmation code (at most one a minute). */
    @PostMapping("/me/verify-email/resend")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resendVerification(@AuthenticationPrincipal Long userId) {
        verification.resend(userId);
    }

    public record ChangePasswordRequest(
            @NotBlank String currentPassword,
            @NotBlank @Size(min = 8, max = 72, message = "must be 8 to 72 characters") String newPassword) {
    }

    public record DeleteAccountRequest(@NotBlank String password) {
    }

    @PostMapping("/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@AuthenticationPrincipal Long userId,
                               @Valid @RequestBody ChangePasswordRequest request) {
        accountService.changePassword(userId, request.currentPassword(), request.newPassword());
    }

    /** Deletes the account and everything in it. Needs the password to confirm. */
    @PostMapping("/me/delete")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAccount(@AuthenticationPrincipal Long userId,
                              @Valid @RequestBody DeleteAccountRequest request) {
        accountService.deleteAccount(userId, request.password());
    }

    /** The logged-in user's own account. Needs a valid token. */
    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal Long userId) {
        return profileService.me(userId);
    }

    /** Change your display name, bio or photo link. Only the fields you send change. */
    @PatchMapping("/me")
    public UserResponse updateMe(@AuthenticationPrincipal Long userId,
                                 @Valid @RequestBody UpdateProfileRequest request) {
        return profileService.updateMe(userId, request);
    }

    public record AvatarRequest(@NotBlank String publicId) {
    }

    /** Set your profile photo after uploading it with an avatar upload ticket. */
    @PutMapping("/me/avatar")
    public UserResponse setAvatar(@AuthenticationPrincipal Long userId,
                                  @Valid @RequestBody AvatarRequest request) {
        return profileService.setAvatar(userId, request.publicId());
    }

    @DeleteMapping("/me/avatar")
    public UserResponse removeAvatar(@AuthenticationPrincipal Long userId) {
        return profileService.removeAvatar(userId);
    }

    /** Find people by the start of their username or display name (up to 20). */
    @GetMapping("/search")
    public List<ProfileResponse> search(@RequestParam(name = "q", defaultValue = "") String query) {
        return profileService.search(query);
    }

    /** Anyone's public profile, with follower/following/video counts. */
    @GetMapping("/{username}")
    public ProfileDetailsResponse profile(@AuthenticationPrincipal Long userId, @PathVariable String username) {
        return profileService.details(userId, username);
    }
}
