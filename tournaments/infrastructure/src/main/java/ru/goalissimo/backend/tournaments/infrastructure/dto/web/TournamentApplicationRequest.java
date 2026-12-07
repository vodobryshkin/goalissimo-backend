package ru.goalissimo.backend.tournaments.infrastructure.dto.web;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

/**
 * Данные команды для подачи заявки на участие в турнире.
 */
@Data
public class TournamentApplicationRequest {

    /**
     * Идентификатор команды, которую тренер представляет.
     */
    @NotNull
    @Positive
    private Long teamId;
}
