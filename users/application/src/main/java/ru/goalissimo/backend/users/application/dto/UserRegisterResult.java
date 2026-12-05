package ru.goalissimo.backend.users.application.dto;

/**
 * Идентификатор и логин зарегистрированного пользователя.
 *
 * @param id идентификатор пользователя
 * @param username логин
 */
public record UserRegisterResult(
        Long id, String username
) {
}
