package ru.linkshortener.core;

/**
 * Результат попытки перехода по короткой ссылке.
 */
public final class LinkAccessResult {
    public enum Status {
        REDIRECT,
        LIMIT_EXHAUSTED,
        EXPIRED,
        NOT_FOUND
    }

    private final Status status;
    private final ShortLink link;

    private LinkAccessResult(Status status, ShortLink link) {
        this.status = status;
        this.link = link;
    }

    public static LinkAccessResult of(Status status, ShortLink link) {
        return new LinkAccessResult(status, link);
    }

    public Status getStatus() {
        return status;
    }

    public ShortLink getLink() {
        return link;
    }
}
