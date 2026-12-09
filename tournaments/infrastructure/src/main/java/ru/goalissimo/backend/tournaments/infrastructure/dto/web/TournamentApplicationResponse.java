package ru.goalissimo.backend.tournaments.infrastructure.dto.web;

import lombok.Data;

/**
 * Подтверждение регистрации заявки на участие в турнире.
 */
@Data
public final class TournamentApplicationResponse {

    /**
     * Идентификатор заявки.
     */
    private final long id;

    /**
     * Идентификатор выбранного турнира.
     */
    private final long tournamentId;

    /**
     * Идентификатор команды тренера.
     */
    private final long teamId;
}
