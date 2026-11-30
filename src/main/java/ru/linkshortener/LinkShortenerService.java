package ru.linkshortener;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Stores links in memory and assigns a unique Base62 alias to each request.
 */
public final class LinkShortenerService {
    private static final char[] BASE_62 = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ".toCharArray();

    private final String domain;
    private final AtomicLong sequence = new AtomicLong();
    private final Map<String, ShortLink> linksByAlias = new HashMap<>();

    public LinkShortenerService(String domain) {
        if (domain == null || domain.trim().isEmpty()) {
            throw new IllegalArgumentException("Домен не должен быть пустым");
        }
        this.domain = domain;
    }

    /**
     * Always creates a new alias, including when another user has shortened the same original URL.
     */
    public synchronized ShortLink shorten(String originalUrl, UUID ownerId) {
        if (originalUrl == null || originalUrl.trim().isEmpty()) {
            throw new IllegalArgumentException("URL не должен быть пустым");
        }
        if (ownerId == null) {
            throw new IllegalArgumentException("UUID пользователя не должен быть пустым");
        }

        String alias = toBase62(sequence.incrementAndGet());
        ShortLink shortLink = new ShortLink(originalUrl, "https://" + domain + "/" + alias, ownerId);
        linksByAlias.put(alias, shortLink);
        return shortLink;
    }

    public synchronized ShortLink findByAlias(String alias) {
        return linksByAlias.get(alias);
    }

    private String toBase62(long number) {
        StringBuilder result = new StringBuilder();
        do {
            result.append(BASE_62[(int) (number % BASE_62.length)]);
            number /= BASE_62.length;
        } while (number > 0);
        return result.reverse().toString();
    }
}
