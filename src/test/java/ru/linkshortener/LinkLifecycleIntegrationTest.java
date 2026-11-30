package ru.linkshortener;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Properties;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import ru.linkshortener.config.ApplicationConfig;
import ru.linkshortener.core.LinkAccessResult;
import ru.linkshortener.core.LinkManagementStatus;
import ru.linkshortener.core.LinkShortenerService;
import ru.linkshortener.infrastructure.UserIdentityStore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class LinkLifecycleIntegrationTest {
    @Test
    void configIdentityAndLinkLifecycleWorkTogether() throws Exception {
        Path identityFile = Files.createTempFile("link-shortener-user", ".txt");
        Files.delete(identityFile);
        Properties properties = new Properties();
        properties.setProperty("link.domain", "short.example");
        properties.setProperty("link.default.max-visits", "2");
        properties.setProperty("link.ttl-seconds", "3600");
        properties.setProperty("link.cleanup-interval-seconds", "30");
        properties.setProperty("user.storage.file", identityFile.toString());
        ApplicationConfig config = ApplicationConfig.fromProperties(properties);

        UserIdentityStore ownerStore = new UserIdentityStore(identityFile);
        UUID ownerId = ownerStore.getOrCreateUserId();
        UserIdentityStore reloadedStore = new UserIdentityStore(identityFile);
        UUID anotherUserId = UUID.randomUUID();

        try (LinkShortenerService service = new LinkShortenerService(config.getDomain(),
                config.getDefaultMaxVisits(), config.getLinkLifetime(), config.getCleanupInterval())) {
            String firstAlias = "1";
            service.shorten("https://example.com", ownerId);
            service.shorten("https://example.com", anotherUserId);

            assertEquals(ownerId, reloadedStore.getUserId());
            assertNotEquals(LinkAccessResult.Status.NOT_FOUND, service.follow(firstAlias).getStatus());
            assertEquals(LinkManagementStatus.FORBIDDEN, service.delete(firstAlias, anotherUserId));
            assertEquals(LinkManagementStatus.DELETED, service.delete(firstAlias, ownerId));
        } finally {
            Files.deleteIfExists(identityFile);
        }
    }
}
