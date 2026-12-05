package ru.goalissimo.backend.users.infrastructure.dto.web;

import lombok.Data;

/**
 * Данные зарегистрированного пользователя в ответе HTTP.
 */
@Data
public final class UserRegisterResponse {

    /**
     * Идентификатор пользователя.
     */
    private final Long id;

    /**
     * Логин пользователя.
     */
    private final String username;
}
