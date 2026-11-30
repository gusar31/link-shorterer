package ru.linkshortener.infrastructure;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.UUID;

/**
 * Хранит UUID текущего пользователя между запусками консольного приложения.
 */
public final class UserIdentityStore {
    private final Path storagePath;
    private UUID userId;

    public UserIdentityStore(Path storagePath) throws IOException {
        this.storagePath = storagePath;
        if (Files.exists(storagePath)) {
            userId = UUID.fromString(new String(Files.readAllBytes(storagePath), StandardCharsets.UTF_8).trim());
        }
    }

    public UUID getUserId() {
        return userId;
    }

    /**
     * Создаёт UUID только при первом создании ссылки и записывает его в файл.
     */
    public UUID getOrCreateUserId() throws IOException {
        if (userId == null) {
            userId = UUID.randomUUID();
            Files.write(
                    storagePath,
                    userId.toString().getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE,
                    StandardOpenOption.TRUNCATE_EXISTING
            );
        }
        return userId;
    }

    /**
     * Переключает активного пользователя по известному UUID.
     */
    public void switchTo(UUID userId) throws IOException {
        if (userId == null) {
            throw new IllegalArgumentException("UUID пользователя не должен быть пустым");
        }
        this.userId = userId;
        Files.write(
                storagePath,
                userId.toString().getBytes(StandardCharsets.UTF_8),
                StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING
        );
    }
}
