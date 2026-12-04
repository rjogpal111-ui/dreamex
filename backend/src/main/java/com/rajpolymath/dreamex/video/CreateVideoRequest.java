package com.rajpolymath.dreamex.video;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/** Sent after the app has uploaded the file to Cloudinary with an upload ticket. */
public record CreateVideoRequest(
        @NotBlank @Size(max = 255) String publicId,
        @Size(max = 2200) String caption,
        @PositiveOrZero Double durationSeconds,
        @PositiveOrZero Integer width,
        @PositiveOrZero Integer height
) {
}
