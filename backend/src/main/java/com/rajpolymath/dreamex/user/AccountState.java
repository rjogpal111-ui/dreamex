package com.rajpolymath.dreamex.user;

import java.time.LocalDateTime;

/** The two account facts checked on every logged-in request. */
public record AccountState(LocalDateTime bannedAt, boolean emailVerified) {
}
