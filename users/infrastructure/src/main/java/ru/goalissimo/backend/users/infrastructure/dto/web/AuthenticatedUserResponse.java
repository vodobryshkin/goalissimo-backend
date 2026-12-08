package ru.goalissimo.backend.users.infrastructure.dto.web;

import java.util.List;
import lombok.Data;

/**
 * Идентификатор, логин и назначенные роли вошедшего пользователя.
 */
@Data
public final class AuthenticatedUserResponse {

    /**
     * Идентификатор пользователя.
     */
    private final Long id;

    /**
     * Логин пользователя.
     */
    private final String username;

    /**
     * Коды ролей пользователя.
     */
    private final List<String> roles;
}
