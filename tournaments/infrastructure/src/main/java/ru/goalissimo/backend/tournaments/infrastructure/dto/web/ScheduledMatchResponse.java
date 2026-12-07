package ru.goalissimo.backend.tournaments.infrastructure.dto.web;

import java.time.Instant;
import lombok.Data;

/**
 * Матч актуального расписания турнира.
 */
@Data
public final class ScheduledMatchResponse {

    /**
     * Идентификатор сохранённого матча.
     */
    private final long id;

    /**
     * Первая команда.
     */
    private final TournamentTeamResponse firstTeam;

    /**
     * Вторая команда.
     */
    private final TournamentTeamResponse secondTeam;

    /**
     * Площадка и её адрес.
     */
    private final ScheduledStadiumResponse stadium;

    /**
     * Начало матча в UTC.
     */
    private final Instant start;

    /**
     * Окончание матча в UTC.
     */
    private final Instant end;
}
