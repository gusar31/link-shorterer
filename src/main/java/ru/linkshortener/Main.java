package ru.linkshortener;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.Paths;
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
            UserIdentityStore identityStore = new UserIdentityStore(Paths.get(".link-shortener-user"));
            System.out.println("Сервис сокращения ссылок");
            if (identityStore.getUserId() != null) {
                System.out.println("UUID текущего пользователя: " + identityStore.getUserId());
            }
            boolean running = true;
            while (running) {
                shortener.cleanupExpiredLinks();
                System.out.println("\n1 — сократить URL; 2 — перейти по короткой ссылке; 3 — изменить лимит; 4 — удалить ссылку; 0 — выход");
                System.out.print("Выберите действие: ");
                String command = scanner.nextLine().trim();

                if ("1".equals(command)) {
                    createLink(scanner, shortener, identityStore);
                } else if ("2".equals(command)) {
                    followLink(scanner, shortener);
                } else if ("3".equals(command)) {
                    updateLimit(scanner, shortener, identityStore.getUserId());
                } else if ("4".equals(command)) {
                    deleteLink(scanner, shortener, identityStore.getUserId());
                } else if ("0".equals(command)) {
                    running = false;
                } else {
                    System.out.println("Неизвестная команда.");
                }
            }
        } catch (IllegalArgumentException exception) {
            System.err.println("Ошибка: некорректные данные.");
        } catch (IOException exception) {
            System.err.println("Ошибка сохранения UUID пользователя: " + exception.getMessage());
        } finally {
            shortener.close();
        }
    }

    private static void createLink(Scanner scanner, LinkShortenerService shortener, UserIdentityStore identityStore) throws IOException {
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
            boolean isNewUser = identityStore.getUserId() == null;
            UUID userId = identityStore.getOrCreateUserId();
            if (isNewUser) {
                System.out.println("Создан UUID пользователя: " + userId);
            }
            ShortLink shortLink = enteredLimit.isEmpty() ? shortener.shorten(originalUrl, userId)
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
            openInBrowser(link.getOriginalUrl());
        } else if (result.getStatus() == LinkAccessResult.Status.LIMIT_EXHAUSTED) {
            System.out.println("Уведомление: лимит переходов исчерпан. Ссылка недоступна.");
        } else if (result.getStatus() == LinkAccessResult.Status.EXPIRED) {
            System.out.println("Уведомление: срок действия ссылки истёк. Ссылка удалена.");
        } else {
            System.out.println("Ссылка не найдена.");
        }
    }

    private static void updateLimit(Scanner scanner, LinkShortenerService shortener, UUID userId) {
        if (userId == null) {
            System.out.println("Сначала создайте ссылку: UUID пользователя ещё не сформирован.");
            return;
        }
        System.out.print("Введите код или короткую ссылку: ");
        String alias = extractAlias(scanner.nextLine().trim());
        System.out.print("Введите новый лимит переходов: ");
        try {
            int maxVisits = Integer.parseInt(scanner.nextLine().trim());
            printManagementResult(shortener.updateMaxVisits(alias, userId, maxVisits), "Лимит переходов изменён.");
        } catch (IllegalArgumentException exception) {
            System.out.println("Ошибка: лимит переходов должен быть положительным целым числом.");
        }
    }

    private static void deleteLink(Scanner scanner, LinkShortenerService shortener, UUID userId) {
        if (userId == null) {
            System.out.println("Сначала создайте ссылку: UUID пользователя ещё не сформирован.");
            return;
        }
        System.out.print("Введите код или короткую ссылку: ");
        String alias = extractAlias(scanner.nextLine().trim());
        printManagementResult(shortener.delete(alias, userId), "Ссылка удалена.");
    }

    private static void printManagementResult(LinkManagementStatus status, String successMessage) {
        if (status == LinkManagementStatus.UPDATED || status == LinkManagementStatus.DELETED) {
            System.out.println(successMessage);
        } else if (status == LinkManagementStatus.FORBIDDEN) {
            System.out.println("Уведомление: изменять или удалять ссылку может только её создатель.");
        } else if (status == LinkManagementStatus.EXPIRED) {
            System.out.println("Уведомление: срок действия ссылки истёк. Ссылка удалена.");
        } else {
            System.out.println("Ссылка не найдена.");
        }
    }

    private static void openInBrowser(String originalUrl) {
        try {
            if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                System.out.println("Браузер недоступен. Откройте URL вручную: " + originalUrl);
                return;
            }
            Desktop.getDesktop().browse(new URI(originalUrl));
        } catch (IOException | URISyntaxException | UnsupportedOperationException exception) {
            System.out.println("Не удалось открыть браузер. Откройте URL вручную: " + originalUrl);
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
