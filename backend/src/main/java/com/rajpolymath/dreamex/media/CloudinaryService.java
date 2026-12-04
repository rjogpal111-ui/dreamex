package com.rajpolymath.dreamex.media;

import com.rajpolymath.dreamex.common.error.ServiceUnavailableException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Signs direct uploads from the app to Cloudinary and builds the links used to show media.
 * The app never sees the API secret: it gets a one-time signature for one exact file name.
 */
@Service
public class CloudinaryService {

    private static final Logger log = LoggerFactory.getLogger(CloudinaryService.class);

    private static final Pattern URL = Pattern.compile("^cloudinary://([^:]+):([^@]+)@([^/?#]+)$");

    private final String apiKey;
    private final String apiSecret;
    private final String cloudName;
    private final Clock clock;
    private final boolean deleteRemote;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    @Autowired
    public CloudinaryService(@Value("${dreamex.cloudinary.url:}") String cloudinaryUrl,
                             @Value("${dreamex.cloudinary.delete-remote:true}") boolean deleteRemote) {
        this(cloudinaryUrl, Clock.systemUTC(), deleteRemote);
    }

    CloudinaryService(String cloudinaryUrl, Clock clock) {
        this(cloudinaryUrl, clock, false);
    }

    CloudinaryService(String cloudinaryUrl, Clock clock, boolean deleteRemote) {
        this.clock = clock;
        this.deleteRemote = deleteRemote;
        Matcher m = URL.matcher(clean(cloudinaryUrl));
        if (m.matches()) {
            this.apiKey = m.group(1);
            this.apiSecret = m.group(2);
            this.cloudName = m.group(3);
        } else {
            this.apiKey = null;
            this.apiSecret = null;
            this.cloudName = null;
        }
    }

    /** Forgives common copy-paste slips: spaces, quotes, and a leading "CLOUDINARY_URL=". */
    static String clean(String raw) {
        if (raw == null) return "";
        String v = raw.replaceAll("\\s+", "");
        if (v.regionMatches(true, 0, "CLOUDINARY_URL=", 0, "CLOUDINARY_URL=".length())) {
            v = v.substring("CLOUDINARY_URL=".length());
        }
        v = v.replace("\"", "").replace("'", "").replace("<", "").replace(">", "");
        return v;
    }

    public boolean isConfigured() {
        return cloudName != null;
    }

    /** A one-time permission slip to upload one file of this kind into the user's own folder. */
    public UploadTicket ticket(MediaKind kind, Long userId) {
        requireConfigured();
        String publicId = folderFor(kind, userId) + UUID.randomUUID().toString().replace("-", "");
        long timestamp = clock.instant().getEpochSecond();
        Map<String, String> params = new TreeMap<>();
        params.put("public_id", publicId);
        params.put("timestamp", String.valueOf(timestamp));
        String uploadUrl = "https://api.cloudinary.com/v1_1/" + cloudName + "/" + kind.resourceType() + "/upload";
        return new UploadTicket(uploadUrl, apiKey, timestamp, publicId, sign(params), kind.maxBytes());
    }

    /** True when this Cloudinary file name was handed out to this user for this kind of media. */
    public boolean belongsTo(String publicId, MediaKind kind, Long userId) {
        String folder = folderFor(kind, userId);
        return publicId != null && publicId.startsWith(folder)
                && publicId.length() > folder.length()
                && publicId.substring(folder.length()).matches("[a-f0-9]{32}");
    }

    /** Removes a file from Cloudinary. Best effort: a failure is logged, never thrown. */
    public void delete(String publicId, MediaKind kind) {
        if (!isConfigured() || !deleteRemote) return;
        Map<String, String> params = new TreeMap<>();
        params.put("public_id", publicId);
        params.put("timestamp", String.valueOf(clock.instant().getEpochSecond()));
        params.put("invalidate", "true");
        String form = "public_id=" + enc(publicId)
                + "&timestamp=" + params.get("timestamp")
                + "&invalidate=true"
                + "&api_key=" + enc(apiKey)
                + "&signature=" + sign(params);
        HttpRequest request = HttpRequest.newBuilder(URI.create(
                        "https://api.cloudinary.com/v1_1/" + cloudName + "/" + kind.resourceType() + "/destroy"))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();
        try {
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 300) {
                log.warn("Cloudinary delete of {} failed: {} {}", publicId, response.statusCode(), response.body());
            }
        } catch (Exception e) {
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            log.warn("Cloudinary delete of {} failed", publicId, e);
        }
    }

    private static String enc(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    public String videoUrl(String publicId) {
        requireConfigured();
        // The original file, untouched: on-the-fly changes to big videos are refused on the free plan.
        return "https://res.cloudinary.com/" + cloudName + "/video/upload/" + publicId + ".mp4";
    }

    /** First frame as a portrait picture, for grids. */
    public String thumbnailUrl(String publicId) {
        requireConfigured();
        return "https://res.cloudinary.com/" + cloudName + "/video/upload/so_0,c_fill,w_360,h_640,q_auto/"
                + publicId + ".jpg";
    }

    /** Square photo cropped around the face. */
    public String avatarUrl(String publicId) {
        requireConfigured();
        return "https://res.cloudinary.com/" + cloudName + "/image/upload/c_fill,g_face,w_256,h_256,q_auto,f_auto/"
                + publicId;
    }

    /** Cloudinary's rule: sort the parameters, join them as a=1&b=2, add the secret, SHA-1, hex. */
    String sign(Map<String, String> params) {
        String toSign = new TreeMap<>(params).entrySet().stream()
                .map(e -> e.getKey() + "=" + e.getValue())
                .collect(Collectors.joining("&")) + apiSecret;
        try {
            byte[] digest = MessageDigest.getInstance("SHA-1").digest(toSign.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-1 not available", e);
        }
    }

    private static String folderFor(MediaKind kind, Long userId) {
        return "dreamex/" + kind.folder() + "/u" + userId + "/";
    }

    private void requireConfigured() {
        if (!isConfigured()) {
            throw new ServiceUnavailableException("Uploads are not set up on this server yet");
        }
    }
}
