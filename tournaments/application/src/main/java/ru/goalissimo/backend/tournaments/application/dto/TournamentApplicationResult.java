package ru.goalissimo.backend.tournaments.application.dto;

import lombok.Data;

/**
 * Идентификаторы зарегистрированной заявки, турнира и команды.
 */
@Data
public final class TournamentApplicationResult {

    private final long id;
    private final long tournamentId;
    private final long teamId;
}
