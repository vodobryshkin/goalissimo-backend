package ru.goalissimo.backend.users.domain.model;

/**
 * Состояние заявки на дополнительную роль.
 */
public enum RoleApplicationStatus {

    /**
     * Заявка ожидает решения организатора.
     */
    PENDING,

    /**
     * Организатор одобрил заявку.
     */
    APPROVED,

    /**
     * Организатор отклонил заявку.
     */
    REJECTED
}
