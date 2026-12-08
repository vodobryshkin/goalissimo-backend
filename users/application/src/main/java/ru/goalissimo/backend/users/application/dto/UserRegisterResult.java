package ru.goalissimo.backend.users.application.dto;

import lombok.Data;

/**
 * Идентификатор и логин зарегистрированного пользователя.
 */
@Data
public final class UserRegisterResult {

    /**
     * Идентификатор пользователя.
     */
    private final Long id;

    /**
     * Логин пользователя.
     */
    private final String username;
}
