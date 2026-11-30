package ru.linkshortener;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Scanner;
import java.util.UUID;

/**
 * Точка входа в консольное приложение сокращения ссылок.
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
            boolean running = true;
            while (running) {
                shortener.cleanupExpiredLinks();
                System.out.println("\n1 — сократить URL; 2 — перейти по короткой ссылке; 0 — выход");
                System.out.print("Выберите действие: ");
                String command = scanner.nextLine().trim();

                if ("1".equals(command)) {
                    createLink(scanner, shortener, userId);
                } else if ("2".equals(command)) {
                    followLink(scanner, shortener);
                } else if ("0".equals(command)) {
                    running = false;
                } else {
                    System.out.println("Неизвестная команда.");
                }
            }
        } catch (IllegalArgumentException exception) {
            System.err.println("Ошибка: UUID имеет неверный формат.");
        } finally {
            shortener.close();
        }
    }

    private static void createLink(Scanner scanner, LinkShortenerService shortener, UUID userId) {
        System.out.print("Введите длинный URL: ");
        String originalUrl = scanner.nextLine().trim();
        if (!isHttpUrl(originalUrl)) {
            System.out.println("Ошибка: укажите корректный URL с протоколом http или https.");
            return;
        }

        System.out.print("Максимальное число переходов (Enter — " + LinkShortenerService.DEFAULT_MAX_VISITS + "): ");
        String enteredLimit = scanner.nextLine().trim();
        try {
            int maxVisits = enteredLimit.isEmpty()
                    ? LinkShortenerService.DEFAULT_MAX_VISITS
                    : Integer.parseInt(enteredLimit);
            ShortLink shortLink = enteredLimit.isEmpty()
                    ? shortener.shorten(originalUrl, userId)
                    : shortener.shorten(originalUrl, userId, maxVisits);
            System.out.println("Короткая ссылка: " + shortLink.getShortUrl());
            System.out.println("Лимит: " + shortLink.getMaxVisits() + "; действует до: " + shortLink.getExpiresAt());
        } catch (IllegalArgumentException exception) {
            System.out.println("Ошибка: лимит переходов должен быть положительным целым числом.");
        }
    }

    private static void followLink(Scanner scanner, LinkShortenerService shortener) {
        System.out.print("Введите код или короткую ссылку: ");
        String alias = extractAlias(scanner.nextLine().trim());
        LinkAccessResult result = shortener.follow(alias);

        if (result.getStatus() == LinkAccessResult.Status.REDIRECT) {
            ShortLink link = result.getLink();
            System.out.println("Переход разрешён: " + link.getOriginalUrl());
            System.out.println("Использовано переходов: " + link.getVisits() + "/" + link.getMaxVisits());
        } else if (result.getStatus() == LinkAccessResult.Status.LIMIT_EXHAUSTED) {
            System.out.println("Уведомление: лимит переходов исчерпан. Ссылка недоступна.");
        } else if (result.getStatus() == LinkAccessResult.Status.EXPIRED) {
            System.out.println("Уведомление: срок действия ссылки истёк. Ссылка удалена.");
        } else {
            System.out.println("Ссылка не найдена.");
        }
    }

    private static String extractAlias(String value) {
        int lastSlash = value.lastIndexOf('/');
        return lastSlash >= 0 ? value.substring(lastSlash + 1) : value;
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
