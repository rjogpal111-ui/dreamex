package com.rajpolymath.dreamex.safety;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Report a video (videoId) or a person (username), with a reason. */
public record ReportRequest(Long videoId, String username, @NotBlank @Size(max = 500) String reason) {
}
