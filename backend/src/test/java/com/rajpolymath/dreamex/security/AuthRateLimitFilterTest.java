package com.rajpolymath.dreamex.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class AuthRateLimitFilterTest {

    @Test
    void allowsUpToTheLimitThenBlocks() {
        AuthRateLimitFilter filter = new AuthRateLimitFilter(3, 3, new ObjectMapper());
        Duration window = Duration.ofMinutes(5);

        assertThat(filter.allow("login:1.2.3.4", 3, window)).isTrue();
        assertThat(filter.allow("login:1.2.3.4", 3, window)).isTrue();
        assertThat(filter.allow("login:1.2.3.4", 3, window)).isTrue();
        assertThat(filter.allow("login:1.2.3.4", 3, window)).isFalse();
        // A different address has its own allowance.
        assertThat(filter.allow("login:5.6.7.8", 3, window)).isTrue();
    }
}
