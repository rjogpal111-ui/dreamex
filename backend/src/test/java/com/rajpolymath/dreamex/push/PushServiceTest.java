package com.rajpolymath.dreamex.push;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class PushServiceTest {

    private final ObjectMapper mapper = new ObjectMapper();

    private String serviceAccountJson(KeyPair keys) throws Exception {
        String pem = "-----BEGIN PRIVATE KEY-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(keys.getPrivate().getEncoded())
                + "\n-----END PRIVATE KEY-----\n";
        return mapper.writeValueAsString(Map.of(
                "type", "service_account",
                "project_id", "dreamex-test",
                "client_email", "firebase@dreamex-test.iam.gserviceaccount.com",
                "private_key", pem));
    }

    @Test
    void readsServiceAccountAndSignsGoogleAssertion() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair keys = generator.generateKeyPair();
        String json = serviceAccountJson(keys);

        PushService plain = new PushService(null, mapper, null, json);
        PushService base64 = new PushService(null, mapper, null,
                Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8)));
        assertThat(plain.isConfigured()).isTrue();
        assertThat(base64.isConfigured()).isTrue();

        Claims claims = Jwts.parser().verifyWith(keys.getPublic()).build()
                .parseSignedClaims(plain.assertion(Instant.now())).getPayload();
        assertThat(claims.getIssuer()).isEqualTo("firebase@dreamex-test.iam.gserviceaccount.com");
        assertThat(claims.getAudience()).contains("https://oauth2.googleapis.com/token");
        assertThat(claims.get("scope", String.class)).contains("firebase.messaging");
    }

    @Test
    void offWhenMissingOrBroken() {
        assertThat(new PushService(null, mapper, null, "").isConfigured()).isFalse();
        assertThat(new PushService(null, mapper, null, "{not json").isConfigured()).isFalse();
    }
}
