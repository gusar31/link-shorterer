package ru.linkshortener.core;

/**
 * Результат изменения или удаления ссылки её владельцем.
 */
public enum LinkManagementStatus {
    UPDATED,
    DELETED,
    FORBIDDEN,
    EXPIRED,
    NOT_FOUND
}
