package com.rajpolymath.dreamex.push;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Sends phone pop-up notifications through Firebase Cloud Messaging (HTTP v1).
 * Switched off (does nothing) until FIREBASE_SERVICE_ACCOUNT is set.
 */
@Service
public class PushService {

    private static final Logger log = LoggerFactory.getLogger(PushService.class);
    private static final String SCOPE = "https://www.googleapis.com/auth/firebase.messaging";
    private static final String TOKEN_URL = "https://oauth2.googleapis.com/token";

    private final DeviceTokenRepository devices;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate tx;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    private final String projectId;
    private final String clientEmail;
    private final PrivateKey privateKey;

    private String accessToken;
    private Instant accessTokenExpiry = Instant.EPOCH;

    @Autowired
    public PushService(DeviceTokenRepository devices, ObjectMapper objectMapper, TransactionTemplate tx,
                       @Value("${dreamex.push.firebase-service-account:}") String serviceAccount) {
        this.devices = devices;
        this.objectMapper = objectMapper;
        this.tx = tx;
        ServiceAccount account = ServiceAccount.parse(serviceAccount, objectMapper);
        this.projectId = account == null ? null : account.projectId();
        this.clientEmail = account == null ? null : account.clientEmail();
        this.privateKey = account == null ? null : account.privateKey();
        if (account == null && serviceAccount != null && !serviceAccount.isBlank()) {
            log.warn("FIREBASE_SERVICE_ACCOUNT is set but could not be read; phone notifications are off");
        }
    }

    public boolean isConfigured() {
        return projectId != null;
    }

    /** Pops up a notification on all of this user's phones. Runs in the background. */
    @Async
    public void notifyUser(Long userId, String title, String body, Map<String, String> data) {
        if (!isConfigured()) return;
        List<String> tokens = tx.execute(status ->
                devices.findByUserId(userId).stream().map(DeviceToken::getToken).toList());
        if (tokens == null || tokens.isEmpty()) return;
        try {
            String bearer = accessToken();
            for (String token : tokens) {
                send(bearer, token, title, body, data);
            }
        } catch (Exception e) {
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            log.warn("Push to user {} failed", userId, e);
        }
    }

    private void send(String bearer, String token, String title, String body, Map<String, String> data)
            throws Exception {
        Map<String, Object> message = new LinkedHashMap<>();
        message.put("token", token);
        message.put("notification", Map.of("title", title, "body", body));
        message.put("data", data);
        message.put("android", Map.of("priority", "high"));
        HttpRequest request = HttpRequest.newBuilder(URI.create(
                        "https://fcm.googleapis.com/v1/projects/" + projectId + "/messages:send"))
                .timeout(Duration.ofSeconds(15))
                .header("Authorization", "Bearer " + bearer)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(Map.of("message", message))))
                .build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        int status = response.statusCode();
        if (status == 404 || (status == 400 && response.body().contains("registration token"))) {
            // The app was uninstalled or the token is old: forget it.
            tx.executeWithoutResult(s -> devices.deleteByTokenValue(token));
        } else if (status >= 300) {
            log.warn("Push failed: {} {}", status, response.body());
        }
    }

    /** A short-lived Google access token, reused until a minute before it expires. */
    private synchronized String accessToken() throws Exception {
        if (accessToken != null && Instant.now().isBefore(accessTokenExpiry.minusSeconds(60))) {
            return accessToken;
        }
        String form = "grant_type=" + URLEncoder.encode("urn:ietf:params:oauth:grant-type:jwt-bearer",
                StandardCharsets.UTF_8) + "&assertion=" + assertion(Instant.now());
        HttpRequest request = HttpRequest.newBuilder(URI.create(TOKEN_URL))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() >= 300) {
            throw new IllegalStateException("Google token request failed: " + response.statusCode() + " "
                    + response.body());
        }
        JsonNode json = objectMapper.readTree(response.body());
        accessToken = json.get("access_token").asText();
        accessTokenExpiry = Instant.now().plusSeconds(json.path("expires_in").asLong(3600));
        return accessToken;
    }

    /** The signed request Google swaps for an access token. */
    String assertion(Instant now) {
        return Jwts.builder()
                .issuer(clientEmail)
                .audience().add(TOKEN_URL).and()
                .claim("scope", SCOPE)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(3600)))
                .signWith(privateKey, Jwts.SIG.RS256)
                .compact();
    }

    record ServiceAccount(String projectId, String clientEmail, PrivateKey privateKey) {

        /** Accepts the JSON file's text, or the same text base64-encoded. Returns null if unusable. */
        static ServiceAccount parse(String raw, ObjectMapper mapper) {
            if (raw == null || raw.isBlank()) return null;
            try {
                String text = raw.trim();
                if (!text.startsWith("{")) {
                    text = new String(Base64.getDecoder().decode(text.replaceAll("\\s+", "")),
                            StandardCharsets.UTF_8);
                }
                JsonNode json = mapper.readTree(text);
                String pem = json.get("private_key").asText()
                        .replace("-----BEGIN PRIVATE KEY-----", "")
                        .replace("-----END PRIVATE KEY-----", "")
                        .replaceAll("\\s+", "");
                PrivateKey key = KeyFactory.getInstance("RSA")
                        .generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(pem)));
                return new ServiceAccount(json.get("project_id").asText(), json.get("client_email").asText(), key);
            } catch (Exception e) {
                return null;
            }
        }
    }
}
