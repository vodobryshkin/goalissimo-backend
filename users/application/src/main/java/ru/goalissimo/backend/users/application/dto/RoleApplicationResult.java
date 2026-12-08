package ru.goalissimo.backend.users.application.dto;

import lombok.Data;
import ru.goalissimo.backend.users.domain.model.RoleApplicationStatus;
import ru.goalissimo.backend.users.domain.model.UserRole;

/**
 * Содержит идентификатор, владельца, роль и состояние заявки.
 */
@Data
public final class RoleApplicationResult {

    private final long id;
    private final long applicantId;
    private final UserRole role;
    private final RoleApplicationStatus status;
}
