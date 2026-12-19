package ru.goalissimo.backend.matches.infrastructure.dto.web;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

/**
 * Запрос на назначение судьи.
 */
@Data
public class MatchRefereeRequest {

    /**
     * Идентификатор профиля судьи (referees.referee_id).
     */
    @Positive
    @NotNull
    private Integer refereeId;
}
