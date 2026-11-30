package ru.linkshortener.core;

import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LinkShortenerServiceTest {
    private static final String URL = "https://ru.stackoverflow.com";

    @Test void createsDifferentLinksForDifferentUsers() { try (LinkShortenerService s = service()) {
        assertNotEquals(s.shorten(URL, UUID.randomUUID()).getShortUrl(), s.shorten(URL, UUID.randomUUID()).getShortUrl()); } }

    @Test void createsDifferentLinksForSameUser() { try (LinkShortenerService s = service()) {
        UUID user = UUID.randomUUID(); assertNotEquals(s.shorten(URL, user).getShortUrl(), s.shorten(URL, user).getShortUrl()); } }

    @Test void supportsSeveralLinksForOneUser() { try (LinkShortenerService s = service()) {
        UUID user = UUID.randomUUID(); assertEquals(user, s.shorten(URL, user).getOwnerId()); assertEquals(user, s.shorten("https://example.com", user).getOwnerId()); } }

    @Test void countsAllowedTransitions() { try (LinkShortenerService s = service()) {
        ShortLink link = s.shorten(URL, UUID.randomUUID(), 3); s.follow("1"); s.follow("1"); assertEquals(2, link.getVisits()); } }

    @Test void blocksWhenVisitLimitReached() { try (LinkShortenerService s = service()) {
        s.shorten(URL, UUID.randomUUID(), 1); assertEquals(LinkAccessResult.Status.REDIRECT, s.follow("1").getStatus()); assertEquals(LinkAccessResult.Status.LIMIT_EXHAUSTED, s.follow("1").getStatus()); } }

    @Test void rejectsNonPositiveVisitLimitOnCreation() { try (LinkShortenerService s = service()) {
        assertThrows(IllegalArgumentException.class, () -> s.shorten(URL, UUID.randomUUID(), 0)); } }

    @Test void ownerCanUpdateVisitLimit() { try (LinkShortenerService s = service()) {
        UUID owner = UUID.randomUUID(); ShortLink link = s.shorten(URL, owner, 1); assertEquals(LinkManagementStatus.UPDATED, s.updateMaxVisits("1", owner, 5)); assertEquals(5, link.getMaxVisits()); } }

    @Test void loweredLimitBlocksFurtherTransitions() { try (LinkShortenerService s = service()) {
        UUID owner = UUID.randomUUID(); s.shorten(URL, owner, 3); s.follow("1"); s.updateMaxVisits("1", owner, 1); assertEquals(LinkAccessResult.Status.LIMIT_EXHAUSTED, s.follow("1").getStatus()); } }

    @Test void prohibitsEditingByAnotherUser() { try (LinkShortenerService s = service()) {
        s.shorten(URL, UUID.randomUUID()); assertEquals(LinkManagementStatus.FORBIDDEN, s.updateMaxVisits("1", UUID.randomUUID(), 10)); } }

    @Test void prohibitsDeletionByAnotherUser() { try (LinkShortenerService s = service()) {
        s.shorten(URL, UUID.randomUUID()); assertEquals(LinkManagementStatus.FORBIDDEN, s.delete("1", UUID.randomUUID())); } }

    @Test void ownerCanDeleteOwnLink() { try (LinkShortenerService s = service()) {
        UUID owner = UUID.randomUUID(); s.shorten(URL, owner); assertEquals(LinkManagementStatus.DELETED, s.delete("1", owner)); assertEquals(LinkAccessResult.Status.NOT_FOUND, s.follow("1").getStatus()); } }

    @Test void returnsNotFoundForUnknownAlias() { try (LinkShortenerService s = service()) {
        assertEquals(LinkAccessResult.Status.NOT_FOUND, s.follow("missing").getStatus()); } }

    @Test void removesExpiredLinkAndReturnsExpirationStatus() throws InterruptedException { try (LinkShortenerService s = expiringService()) {
        s.shorten(URL, UUID.randomUUID()); Thread.sleep(100); assertEquals(LinkAccessResult.Status.EXPIRED, s.follow("1").getStatus()); } }

    @Test void refusesManagementOfExpiredLink() throws InterruptedException { try (LinkShortenerService s = expiringService()) {
        UUID owner = UUID.randomUUID(); s.shorten(URL, owner); Thread.sleep(100); assertEquals(LinkManagementStatus.EXPIRED, s.delete("1", owner)); } }

    private LinkShortenerService service() { return new LinkShortenerService("clck.ru", 3, Duration.ofDays(1), Duration.ofSeconds(1)); }
    private LinkShortenerService expiringService() { return new LinkShortenerService("clck.ru", 3, Duration.ofMillis(10), Duration.ofMillis(5)); }
}
