package com.rajpolymath.dreamex.media;

public enum MediaKind {
    /** Cloudinary's free plan accepts videos up to 100 MB. */
    VIDEO("video", "videos", 100L * 1024 * 1024),
    /** Profile photos; Cloudinary's free plan accepts images up to 10 MB. */
    AVATAR("image", "avatars", 10L * 1024 * 1024);

    private final String resourceType;
    private final String folder;
    private final long maxBytes;

    MediaKind(String resourceType, String folder, long maxBytes) {
        this.resourceType = resourceType;
        this.folder = folder;
        this.maxBytes = maxBytes;
    }

    public String resourceType() {
        return resourceType;
    }

    public String folder() {
        return folder;
    }

    public long maxBytes() {
        return maxBytes;
    }
}
