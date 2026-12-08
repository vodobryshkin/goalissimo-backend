package ru.goalissimo.backend.users.infrastructure.dto.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import ru.goalissimo.backend.users.domain.model.UserRole;

/**
 * Запрос дополнительной роли и, при необходимости, данных профиля.
 */
@Data
public class RoleApplicationRequest {

    /**
     * Запрошенная роль игрока, тренера или судьи.
     */
    @NotNull(message = "ROLE_REQUIRED")
    private UserRole role;

    /**
     * Новые данные игрока.
     */
    @Valid
    private PlayerProfileRequest player;

    /**
     * Новые данные тренера.
     */
    @Valid
    private CoachProfileRequest coach;

    /**
     * Новые данные судьи.
     */
    @Valid
    private RefereeProfileRequest referee;
}
