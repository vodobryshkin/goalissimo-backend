package ru.goalissimo.backend.users.application.dto;

import lombok.Data;
import lombok.ToString;

/**
 * Содержит данные пользователя и новый секрет обновления сеанса.
 */
@Data
public final class UserSessionResult {

    private final UserLoginResult user;

    @ToString.Exclude
    private final String refreshToken;
}
