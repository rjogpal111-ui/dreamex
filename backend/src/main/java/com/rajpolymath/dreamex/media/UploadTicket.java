package com.rajpolymath.dreamex.media;

/**
 * Everything the app needs to upload one file straight to Cloudinary.
 * The app sends file, api_key, timestamp, public_id and signature to uploadUrl.
 */
public record UploadTicket(String uploadUrl, String apiKey, long timestamp, String publicId,
                           String signature, long maxBytes) {
}
