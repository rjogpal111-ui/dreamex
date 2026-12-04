package com.rajpolymath.dreamex.user;

import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final ProfileService profileService;

    public UserController(ProfileService profileService) {
        this.profileService = profileService;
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

    /** Find people by the start of their username or display name (up to 20). */
    @GetMapping("/search")
    public List<ProfileResponse> search(@RequestParam(name = "q", defaultValue = "") String query) {
        return profileService.search(query);
    }

    /** Anyone's public profile. */
    @GetMapping("/{username}")
    public ProfileResponse profile(@PathVariable String username) {
        return profileService.byUsername(username);
    }
}
