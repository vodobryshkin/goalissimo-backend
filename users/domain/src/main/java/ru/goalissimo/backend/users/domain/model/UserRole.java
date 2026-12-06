package ru.goalissimo.backend.users.domain.model;

/**
 * Роль пользователя при проверке доступа.
 */
public enum UserRole {

    /**
     * Базовая роль новой учётной записи.
     */
    ROLE_USER,

    /**
     * Роль игрока.
     */
    ROLE_PLAYER,

    /**
     * Роль тренера.
     */
    ROLE_COACH,

    /**
     * Роль судьи.
     */
    ROLE_REFEREE,

    /**
     * Роль организатора турнира.
     */
    ROLE_ORGANIZER
}
