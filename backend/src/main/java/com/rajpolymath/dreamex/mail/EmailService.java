package com.rajpolymath.dreamex.mail;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Sends email through Brevo's web API. (Render's free plan blocks normal SMTP email ports.)
 * Switched off until BREVO_API_KEY and MAIL_FROM are set.
 */
@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final String apiKey;
    private final String from;
    private final ObjectMapper objectMapper;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    public EmailService(@Value("${dreamex.mail.brevo-api-key:}") String apiKey,
                        @Value("${dreamex.mail.from:}") String from,
                        ObjectMapper objectMapper) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.from = from == null ? "" : from.trim();
        this.objectMapper = objectMapper;
    }

    public boolean isConfigured() {
        return !apiKey.isEmpty() && !from.isEmpty();
    }

    /** Returns true if Brevo accepted the email. */
    public boolean send(String to, String subject, String html) {
        if (!isConfigured()) return false;
        try {
            String body = objectMapper.writeValueAsString(Map.of(
                    "sender", Map.of("name", "Dreamex", "email", from),
                    "to", List.of(Map.of("email", to)),
                    "subject", subject,
                    "htmlContent", html));
            HttpRequest request = HttpRequest.newBuilder(URI.create("https://api.brevo.com/v3/smtp/email"))
                    .timeout(Duration.ofSeconds(15))
                    .header("api-key", apiKey)
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 300) {
                log.warn("Brevo email failed: {} {}", response.statusCode(), response.body());
                return false;
            }
            return true;
        } catch (Exception e) {
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            log.warn("Brevo email failed", e);
            return false;
        }
    }
}
