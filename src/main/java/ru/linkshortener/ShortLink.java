package ru.linkshortener;

import java.util.UUID;

/**
 * A shortened link and the UUID of the user who created it.
 */
public final class ShortLink {
    private final String originalUrl;
    private final String shortUrl;
    private final UUID ownerId;

    public ShortLink(String originalUrl, String shortUrl, UUID ownerId) {
        this.originalUrl = originalUrl;
        this.shortUrl = shortUrl;
        this.ownerId = ownerId;
    }

    public String getOriginalUrl() {
        return originalUrl;
    }

    public String getShortUrl() {
        return shortUrl;
    }

    public UUID getOwnerId() {
        return ownerId;
    }
}
