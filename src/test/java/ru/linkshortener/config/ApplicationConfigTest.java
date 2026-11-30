package ru.linkshortener.config;

import java.time.Duration;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ApplicationConfigTest {
    @Test void readsAllKeyParameters() {
        ApplicationConfig config = ApplicationConfig.fromProperties(properties("10", "3600", "30"));
        assertEquals("short.example", config.getDomain()); assertEquals(10, config.getDefaultMaxVisits());
        assertEquals(Duration.ofHours(1), config.getLinkLifetime()); assertEquals(Duration.ofSeconds(30), config.getCleanupInterval());
    }
    @Test void rejectsMissingProperty() { Properties p = properties("3", "60", "10"); p.remove("link.domain"); assertThrows(IllegalArgumentException.class, () -> ApplicationConfig.fromProperties(p)); }
    @Test void rejectsZeroTtl() { assertThrows(IllegalArgumentException.class, () -> ApplicationConfig.fromProperties(properties("3", "0", "10"))); }
    @Test void rejectsNonNumericLimit() { assertThrows(IllegalArgumentException.class, () -> ApplicationConfig.fromProperties(properties("many", "60", "10"))); }
    private Properties properties(String max, String ttl, String cleanup) {
        Properties p = new Properties(); p.setProperty("link.domain", "short.example"); p.setProperty("link.default.max-visits", max);
        p.setProperty("link.ttl-seconds", ttl); p.setProperty("link.cleanup-interval-seconds", cleanup); p.setProperty("user.storage.file", "user.id"); return p;
    }
}
