package ru.goalissimo.backend.users.application.dto;

import lombok.Data;
import ru.goalissimo.backend.users.domain.model.RoleProfile;

/**
 * Содержит заявку и новые данные профиля, приложенные при подаче.
 */
@Data
public final class RoleApplicationView {

    private final RoleApplicationResult application;
    private final RoleProfile profile;
}
