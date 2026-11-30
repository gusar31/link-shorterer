package ru.linkshortener;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.Paths;
import java.util.Scanner;
import java.util.UUID;
import ru.linkshortener.config.ApplicationConfig;
import ru.linkshortener.core.LinkAccessResult;
import ru.linkshortener.core.LinkManagementStatus;
import ru.linkshortener.core.LinkShortenerService;
import ru.linkshortener.core.ShortLink;
import ru.linkshortener.infrastructure.UserIdentityStore;

/** Консольный интерфейс сервиса сокращения ссылок. */
public final class Main {
    private Main() { }

    public static void main(String[] args) {
        try {
            run(ApplicationConfig.load());
        } catch (IOException | IllegalArgumentException exception) {
            System.err.println("Ошибка запуска: " + exception.getMessage());
        }
    }

    private static void run(ApplicationConfig config) throws IOException {
        try (LinkShortenerService service = new LinkShortenerService(
                config.getDomain(), config.getDefaultMaxVisits(),
                config.getLinkLifetime(), config.getCleanupInterval());
             Scanner scanner = new Scanner(System.in)) {
            UserIdentityStore identityStore = new UserIdentityStore(Paths.get(config.getUserStorageFile()));
            printWelcome(identityStore.getUserId());
            boolean running = true;
            while (running) {
                System.out.print("\nКоманда (help — справка): ");
                String command = scanner.nextLine().trim().toLowerCase();
                if ("1".equals(command) || "create".equals(command)) {
                    createLink(scanner, service, identityStore, config.getDefaultMaxVisits());
                } else if ("2".equals(command) || "open".equals(command)) {
                    followLink(scanner, service);
                } else if ("3".equals(command) || "edit".equals(command)) {
                    updateLimit(scanner, service, identityStore.getUserId());
                } else if ("4".equals(command) || "delete".equals(command)) {
                    deleteLink(scanner, service, identityStore.getUserId());
                } else if ("5".equals(command) || "user".equals(command)) {
                    switchUser(scanner, identityStore);
                } else if ("help".equals(command) || "?".equals(command)) {
                    printHelp();
                } else if ("0".equals(command) || "exit".equals(command)) {
                    running = false;
                } else {
                    System.out.println("Неизвестная команда. Введите help для справки.");
                }
            }
        }
    }

    private static void printWelcome(UUID userId) {
        System.out.println("Сервис сокращения ссылок");
        System.out.println(userId == null ? "UUID будет создан при первом создании ссылки."
                : "Активный UUID пользователя: " + userId);
        printHelp();
    }

    private static void printHelp() {
        System.out.println("1/create — создать; 2/open — открыть в браузере; 3/edit — изменить лимит;");
        System.out.println("4/delete — удалить; 5/user — сменить пользователя по UUID; 0/exit — выход.");
    }

    private static void createLink(Scanner scanner, LinkShortenerService service,
                                   UserIdentityStore identityStore, int defaultMaxVisits) throws IOException {
        System.out.print("Введите длинный URL: ");
        String originalUrl = scanner.nextLine().trim();
        if (!isHttpUrl(originalUrl)) {
            System.out.println("Ошибка: укажите корректный URL с протоколом http или https.");
            return;
        }
        System.out.print("Максимальное число переходов (Enter — " + defaultMaxVisits + "): ");
        String enteredLimit = scanner.nextLine().trim();
        try {
            int maxVisits = enteredLimit.isEmpty() ? defaultMaxVisits : Integer.parseInt(enteredLimit);
            if (maxVisits < 1) throw new IllegalArgumentException();
            boolean isNewUser = identityStore.getUserId() == null;
            UUID userId = identityStore.getOrCreateUserId();
            if (isNewUser) System.out.println("Создан и сохранён UUID пользователя: " + userId);
            ShortLink link = service.shorten(originalUrl, userId, maxVisits);
            System.out.println("Короткая ссылка: " + link.getShortUrl());
            System.out.println("Лимит: " + link.getMaxVisits() + "; действует до: " + link.getExpiresAt());
        } catch (IllegalArgumentException exception) {
            System.out.println("Ошибка: лимит переходов должен быть положительным целым числом.");
        }
    }

    private static void followLink(Scanner scanner, LinkShortenerService service) {
        System.out.print("Введите код или короткую ссылку: ");
        LinkAccessResult result = service.follow(extractAlias(scanner.nextLine().trim()));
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

    private static void updateLimit(Scanner scanner, LinkShortenerService service, UUID userId) {
        if (!hasUser(userId)) return;
        System.out.print("Введите код или короткую ссылку: ");
        String alias = extractAlias(scanner.nextLine().trim());
        System.out.print("Введите новый лимит переходов: ");
        try {
            printManagementResult(service.updateMaxVisits(alias, userId, Integer.parseInt(scanner.nextLine().trim())),
                    "Лимит переходов изменён.");
        } catch (IllegalArgumentException exception) {
            System.out.println("Ошибка: лимит переходов должен быть положительным целым числом.");
        }
    }

    private static void deleteLink(Scanner scanner, LinkShortenerService service, UUID userId) {
        if (!hasUser(userId)) return;
        System.out.print("Введите код или короткую ссылку: ");
        printManagementResult(service.delete(extractAlias(scanner.nextLine().trim()), userId), "Ссылка удалена.");
    }

    private static void switchUser(Scanner scanner, UserIdentityStore identityStore) throws IOException {
        System.out.print("Введите UUID пользователя: ");
        try {
            UUID userId = UUID.fromString(scanner.nextLine().trim());
            identityStore.switchTo(userId);
            System.out.println("Активный пользователь изменён: " + userId);
        } catch (IllegalArgumentException exception) {
            System.out.println("Ошибка: UUID имеет неверный формат.");
        }
    }

    private static boolean hasUser(UUID userId) {
        if (userId != null) return true;
        System.out.println("Сначала создайте ссылку: UUID пользователя ещё не сформирован.");
        return false;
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
