package com.rajpolymath.dreamex.user;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Fields left out (null) stay as they are. An empty bio or avatarUrl clears it;
 * an empty displayName falls back to the username.
 */
public record UpdateProfileRequest(
        @Size(max = 60) String displayName,
        @Size(max = 160) String bio,
        @Size(max = 500)
        @Pattern(regexp = "^$|^https://\\S+$", message = "must be an https:// link")
        String avatarUrl
) {
}
