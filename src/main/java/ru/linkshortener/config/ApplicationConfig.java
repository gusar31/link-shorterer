package ru.linkshortener.config;

import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import java.util.Properties;

/**
 * Настройки приложения, загружаемые из файла application.properties.
 */
public final class ApplicationConfig {
    private static final String CONFIG_RESOURCE = "application.properties";

    private final String domain;
    private final int defaultMaxVisits;
    private final Duration linkLifetime;
    private final Duration cleanupInterval;
    private final String userStorageFile;

    private ApplicationConfig(String domain, int defaultMaxVisits, Duration linkLifetime,
                              Duration cleanupInterval, String userStorageFile) {
        this.domain = domain;
        this.defaultMaxVisits = defaultMaxVisits;
        this.linkLifetime = linkLifetime;
        this.cleanupInterval = cleanupInterval;
        this.userStorageFile = userStorageFile;
    }

    public static ApplicationConfig load() throws IOException {
        Properties properties = new Properties();
        try (InputStream input = ApplicationConfig.class.getClassLoader().getResourceAsStream(CONFIG_RESOURCE)) {
            if (input == null) {
                throw new IOException("Не найден файл конфигурации " + CONFIG_RESOURCE);
            }
            properties.load(input);
        }
        return fromProperties(properties);
    }

    public static ApplicationConfig fromProperties(Properties properties) {
        String domain = required(properties, "link.domain");
        int maxVisits = positiveInt(properties, "link.default.max-visits");
        Duration lifetime = Duration.ofSeconds(positiveLong(properties, "link.ttl-seconds"));
        Duration cleanupInterval = Duration.ofSeconds(positiveLong(properties, "link.cleanup-interval-seconds"));
        String userStorageFile = required(properties, "user.storage.file");
        return new ApplicationConfig(domain, maxVisits, lifetime, cleanupInterval, userStorageFile);
    }

    public String getDomain() { return domain; }
    public int getDefaultMaxVisits() { return defaultMaxVisits; }
    public Duration getLinkLifetime() { return linkLifetime; }
    public Duration getCleanupInterval() { return cleanupInterval; }
    public String getUserStorageFile() { return userStorageFile; }

    private static String required(Properties properties, String key) {
        String value = properties.getProperty(key);
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("Параметр " + key + " не задан");
        }
        return value.trim();
    }

    private static int positiveInt(Properties properties, String key) {
        try {
            int value = Integer.parseInt(required(properties, key));
            if (value < 1) throw new IllegalArgumentException("Параметр " + key + " должен быть положительным");
            return value;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Параметр " + key + " должен быть целым числом", exception);
        }
    }

    private static long positiveLong(Properties properties, String key) {
        try {
            long value = Long.parseLong(required(properties, key));
            if (value < 1) throw new IllegalArgumentException("Параметр " + key + " должен быть положительным");
            return value;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Параметр " + key + " должен быть целым числом", exception);
        }
    }
}
