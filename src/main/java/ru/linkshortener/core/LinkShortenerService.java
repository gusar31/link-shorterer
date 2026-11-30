package ru.linkshortener.core;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Хранит ссылки в памяти и назначает уникальный Base62-код для каждого запроса.
 */
public final class LinkShortenerService implements AutoCloseable {
    private static final char[] BASE_62 = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ".toCharArray();
    public static final int DEFAULT_MAX_VISITS = 3;
    public static final Duration DEFAULT_LIFETIME = Duration.ofDays(1);

    private final String domain;
    private final Duration lifetime;
    private final Duration cleanupInterval;
    private final int defaultMaxVisits;
    private final AtomicLong sequence = new AtomicLong();
    private final Map<String, ShortLink> linksByAlias = new HashMap<>();
    private final Set<String> expiredAliases = new HashSet<>();
    private final ScheduledExecutorService cleanupExecutor;

    public LinkShortenerService(String domain) {
        this(domain, DEFAULT_MAX_VISITS, DEFAULT_LIFETIME);
    }

    public LinkShortenerService(String domain, int defaultMaxVisits, Duration lifetime) {
        this(domain, defaultMaxVisits, lifetime, defaultCleanupInterval(lifetime));
    }

    public LinkShortenerService(String domain, int defaultMaxVisits, Duration lifetime, Duration cleanupInterval) {
        if (domain == null || domain.trim().isEmpty()) {
            throw new IllegalArgumentException("Домен не должен быть пустым");
        }
        if (defaultMaxVisits < 1) {
            throw new IllegalArgumentException("Лимит переходов должен быть положительным");
        }
        if (lifetime == null || lifetime.isNegative() || lifetime.isZero()) {
            throw new IllegalArgumentException("Срок действия ссылки должен быть положительным");
        }
        if (cleanupInterval == null || cleanupInterval.isNegative() || cleanupInterval.isZero()) {
            throw new IllegalArgumentException("Интервал очистки должен быть положительным");
        }
        this.domain = domain;
        this.defaultMaxVisits = defaultMaxVisits;
        this.lifetime = lifetime;
        this.cleanupInterval = cleanupInterval;
        this.cleanupExecutor = Executors.newSingleThreadScheduledExecutor(new DaemonThreadFactory());
        long cleanupPeriodMillis = cleanupInterval.toMillis();
        cleanupExecutor.scheduleAtFixedRate(new Runnable() {
            @Override
            public void run() {
                cleanupExpiredLinks();
            }
        }, cleanupPeriodMillis, cleanupPeriodMillis, TimeUnit.MILLISECONDS);
    }

    /**
     * Создаёт новый код, даже когда другой пользователь сокращает тот же URL.
     */
    public synchronized ShortLink shorten(String originalUrl, UUID ownerId) {
        return shorten(originalUrl, ownerId, defaultMaxVisits);
    }

    /**
     * Создаёт ссылку с лимитом переходов, выбранным её владельцем.
     * Срок действия задаётся сервисом.
     */
    public synchronized ShortLink shorten(String originalUrl, UUID ownerId, int maxVisits) {
        if (originalUrl == null || originalUrl.trim().isEmpty()) {
            throw new IllegalArgumentException("URL не должен быть пустым");
        }
        if (ownerId == null) {
            throw new IllegalArgumentException("UUID пользователя не должен быть пустым");
        }
        if (maxVisits < 1) {
            throw new IllegalArgumentException("Лимит переходов должен быть положительным");
        }

        cleanupExpiredLinks();
        String alias = toBase62(sequence.incrementAndGet());
        ShortLink shortLink = new ShortLink(
                originalUrl,
                "https://" + domain + "/" + alias,
                ownerId,
                maxVisits,
                Instant.now().plus(lifetime)
        );
        linksByAlias.put(alias, shortLink);
        return shortLink;
    }

    /**
     * Регистрирует один переход или возвращает причину недоступности ссылки.
     */
    public synchronized LinkAccessResult follow(String alias) {
        ShortLink shortLink = linksByAlias.get(alias);
        if (shortLink == null) {
            if (expiredAliases.contains(alias)) {
                return LinkAccessResult.of(LinkAccessResult.Status.EXPIRED, null);
            }
            return LinkAccessResult.of(LinkAccessResult.Status.NOT_FOUND, null);
        }
        if (shortLink.isExpired(Instant.now())) {
            linksByAlias.remove(alias);
            expiredAliases.add(alias);
            return LinkAccessResult.of(LinkAccessResult.Status.EXPIRED, shortLink);
        }
        if (shortLink.isVisitLimitReached()) {
            return LinkAccessResult.of(LinkAccessResult.Status.LIMIT_EXHAUSTED, shortLink);
        }

        shortLink.registerVisit();
        return LinkAccessResult.of(LinkAccessResult.Status.REDIRECT, shortLink);
    }

    /**
     * Меняет лимит переходов, если операцию выполняет создатель ссылки.
     */
    public synchronized LinkManagementStatus updateMaxVisits(String alias, UUID requesterId, int maxVisits) {
        if (maxVisits < 1) {
            throw new IllegalArgumentException("Лимит переходов должен быть положительным");
        }
        LinkManagementStatus status = authorizeOwner(alias, requesterId, LinkManagementStatus.UPDATED);
        if (status == LinkManagementStatus.UPDATED) {
            linksByAlias.get(alias).setMaxVisits(maxVisits);
        }
        return status;
    }

    /**
     * Удаляет ссылку, если операцию выполняет её создатель.
     */
    public synchronized LinkManagementStatus delete(String alias, UUID requesterId) {
        LinkManagementStatus status = authorizeOwner(alias, requesterId, LinkManagementStatus.DELETED);
        if (status == LinkManagementStatus.DELETED) {
            linksByAlias.remove(alias);
        }
        return status;
    }

    /**
     * Удаляет все просроченные ссылки из памяти.
     */
    public synchronized void cleanupExpiredLinks() {
        Instant now = Instant.now();
        linksByAlias.entrySet().removeIf(entry -> {
            if (entry.getValue().isExpired(now)) {
                expiredAliases.add(entry.getKey());
                return true;
            }
            return false;
        });
    }

    @Override
    public void close() {
        cleanupExecutor.shutdownNow();
    }

    private LinkManagementStatus authorizeOwner(String alias, UUID requesterId, LinkManagementStatus successStatus) {
        ShortLink shortLink = linksByAlias.get(alias);
        if (shortLink == null) {
            return expiredAliases.contains(alias) ? LinkManagementStatus.EXPIRED : LinkManagementStatus.NOT_FOUND;
        }
        if (shortLink.isExpired(Instant.now())) {
            linksByAlias.remove(alias);
            expiredAliases.add(alias);
            return LinkManagementStatus.EXPIRED;
        }
        if (requesterId == null || !shortLink.getOwnerId().equals(requesterId)) {
            return LinkManagementStatus.FORBIDDEN;
        }
        return successStatus;
    }

    private static final class DaemonThreadFactory implements ThreadFactory {
        @Override
        public Thread newThread(Runnable runnable) {
            Thread thread = new Thread(runnable, "link-expiration-cleaner");
            thread.setDaemon(true);
            return thread;
        }
    }

    private static Duration defaultCleanupInterval(Duration lifetime) {
        if (lifetime == null || lifetime.isNegative() || lifetime.isZero()) {
            throw new IllegalArgumentException("Срок действия ссылки должен быть положительным");
        }
        return Duration.ofMillis(Math.max(1L, Math.min(lifetime.toMillis(), TimeUnit.MINUTES.toMillis(1))));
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
