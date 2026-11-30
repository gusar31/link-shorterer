package ru.linkshortener;

import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class LinkShortenerServiceTest {
    @Test
    void createsDifferentShortLinksForDifferentUsersAndSameUrl() {
        try (LinkShortenerService service = new LinkShortenerService("clck.ru")) {
            String originalUrl = "https://ru.stackoverflow.com";
            ShortLink firstLink = service.shorten(originalUrl, UUID.randomUUID());
            ShortLink secondLink = service.shorten(originalUrl, UUID.randomUUID());

            assertNotEquals(firstLink.getShortUrl(), secondLink.getShortUrl());
        }
    }

    @Test
    void blocksTransitionWhenVisitLimitIsReached() {
        try (LinkShortenerService service = new LinkShortenerService("clck.ru")) {
            ShortLink link = service.shorten("https://ru.stackoverflow.com", UUID.randomUUID(), 1);

            assertEquals(LinkAccessResult.Status.REDIRECT, service.follow("1").getStatus());
            assertEquals(LinkAccessResult.Status.LIMIT_EXHAUSTED, service.follow("1").getStatus());
            assertEquals(1, link.getVisits());
        }
    }

    @Test
    void removesExpiredLinkAndReturnsExpirationNotificationStatus() throws InterruptedException {
        try (LinkShortenerService service = new LinkShortenerService("clck.ru", 3, Duration.ofMillis(10))) {
            service.shorten("https://ru.stackoverflow.com", UUID.randomUUID());

            Thread.sleep(100);

            assertEquals(LinkAccessResult.Status.EXPIRED, service.follow("1").getStatus());
        }
    }

    @Test
    void prohibitsEditingAndDeletingByAnotherUser() {
        try (LinkShortenerService service = new LinkShortenerService("clck.ru")) {
            UUID ownerId = UUID.randomUUID();
            UUID anotherUserId = UUID.randomUUID();
            service.shorten("https://ru.stackoverflow.com", ownerId);

            assertEquals(LinkManagementStatus.FORBIDDEN, service.updateMaxVisits("1", anotherUserId, 10));
            assertEquals(LinkManagementStatus.FORBIDDEN, service.delete("1", anotherUserId));
            assertEquals(LinkManagementStatus.DELETED, service.delete("1", ownerId));
        }
    }
}
