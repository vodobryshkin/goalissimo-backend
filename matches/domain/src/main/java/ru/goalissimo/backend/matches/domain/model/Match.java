package ru.goalissimo.backend.matches.domain.model;

import java.time.Instant;

/**
 * Матч, опубликованный в расписании турнира.
 *
 * @param id идентификатор матча
 * @param tournamentId идентификатор турнира
 * @param firstTeamId идентификатор первой команды
 * @param secondTeamId идентификатор второй команды
 * @param stadiumId идентификатор стадиона
 * @param refereeId идентификатор судьи, если он назначен
 * @param start запланированное время начала
 * @param end запланированное время окончания
 */
public record Match(
        long id, long tournamentId, long firstTeamId, long secondTeamId, long stadiumId,
        Long refereeId, Instant start, Instant end
) {

    /**
     * Проверяет команды и время матча.
     */
    public Match {
        if (firstTeamId == secondTeamId) {
            throw new IllegalArgumentException("MATCH_TEAMS_MUST_DIFFER");
        }
        if (!start.isBefore(end)) {
            throw new IllegalArgumentException("INVALID_MATCH_TIME");
        }
    }
}
