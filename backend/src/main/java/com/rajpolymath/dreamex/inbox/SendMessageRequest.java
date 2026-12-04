package com.rajpolymath.dreamex.inbox;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SendMessageRequest(@NotBlank @Size(max = 1000) String body) {
}
