package ru.linkshortener;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Scanner;
import java.util.UUID;

/**
 * Console entry point for the first iteration of the link-shortening service.
 */
public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        LinkShortenerService shortener = new LinkShortenerService("clck.ru");

        try (Scanner scanner = new Scanner(System.in)) {
            System.out.println("Сервис сокращения ссылок");
            System.out.print("UUID пользователя (Enter — создать нового): ");
            String enteredUuid = scanner.nextLine().trim();
            UUID userId = enteredUuid.isEmpty() ? UUID.randomUUID() : UUID.fromString(enteredUuid);

            System.out.println("Ваш UUID: " + userId);
            System.out.print("Введите длинный URL: ");
            String originalUrl = scanner.nextLine().trim();

            if (!isHttpUrl(originalUrl)) {
                System.err.println("Ошибка: укажите корректный URL с протоколом http или https.");
                return;
            }

            ShortLink shortLink = shortener.shorten(originalUrl, userId);
            System.out.println("Короткая ссылка: " + shortLink.getShortUrl());
        } catch (IllegalArgumentException exception) {
            System.err.println("Ошибка: UUID имеет неверный формат.");
        }
    }

    private static boolean isHttpUrl(String value) {
        try {
            URI uri = new URI(value);
            return uri.getHost() != null
                    && ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()));
        } catch (URISyntaxException exception) {
            return false;
        }
    }
}
