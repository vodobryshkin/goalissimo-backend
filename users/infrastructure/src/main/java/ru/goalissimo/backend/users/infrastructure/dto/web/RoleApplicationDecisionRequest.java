package ru.goalissimo.backend.users.infrastructure.dto.web;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * Запрос решения организатора по заявке.
 */
@Data
public class RoleApplicationDecisionRequest {

    /**
     * Признак одобрения заявки. Значение false отклоняет заявку.
     */
    @NotNull(message = "ROLE_APPLICATION_DECISION_REQUIRED")
    private Boolean approved;
}
