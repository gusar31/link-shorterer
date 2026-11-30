package ru.linkshortener.core;

import java.time.Instant;
import java.util.UUID;

/**
 * Сокращённая ссылка и UUID пользователя, который её создал.
 */
public final class ShortLink {
    private final String originalUrl;
    private final String shortUrl;
    private final UUID ownerId;
    private int maxVisits;
    private final Instant expiresAt;
    private int visits;

    public ShortLink(String originalUrl, String shortUrl, UUID ownerId, int maxVisits, Instant expiresAt) {
        this.originalUrl = originalUrl;
        this.shortUrl = shortUrl;
        this.ownerId = ownerId;
        this.maxVisits = maxVisits;
        this.expiresAt = expiresAt;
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

    public int getMaxVisits() {
        return maxVisits;
    }

    public int getVisits() {
        return visits;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public boolean isExpired(Instant now) {
        return !now.isBefore(expiresAt);
    }

    public boolean isVisitLimitReached() {
        return visits >= maxVisits;
    }

    public void setMaxVisits(int maxVisits) {
        if (maxVisits < 1) {
            throw new IllegalArgumentException("Лимит переходов должен быть положительным");
        }
        this.maxVisits = maxVisits;
    }

    public void registerVisit() {
        if (isVisitLimitReached()) {
            throw new IllegalStateException("Лимит переходов исчерпан");
        }
        visits++;
    }
}
