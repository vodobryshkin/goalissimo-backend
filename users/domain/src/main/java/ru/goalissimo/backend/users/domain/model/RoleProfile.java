package ru.goalissimo.backend.users.domain.model;

/**
 * Профиль одной из ролей, доступных по заявке.
 */
public sealed interface RoleProfile permits PlayerProfile, CoachProfile, RefereeProfile {

    /**
     * Возвращает роль, которой соответствует профиль.
     *
     * @return роль профиля
     */
    UserRole role();
}
