package ru.goalissimo.backend.matches.domain.model;

import java.time.Instant;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

/**
 * Матч, опубликованный в расписании турнира.
 */
@Getter
@EqualsAndHashCode
@ToString
public final class Match {

    /**
     * Идентификатор матча.
     */
    private final long id;

    /**
     * Идентификатор турнира.
     */
    private final long tournamentId;

    /**
     * Идентификатор первой команды.
     */
    private final long firstTeamId;

    /**
     * Идентификатор второй команды.
     */
    private final long secondTeamId;

    /**
     * Идентификатор стадиона.
     */
    private final long stadiumId;

    /**
     * Идентификатор судьи, если он назначен.
     */
    private final Long refereeId;

    /**
     * Запланированное время начала.
     */
    private final Instant start;

    /**
     * Запланированное время окончания.
     */
    private final Instant end;

    /**
     * Создаёт матч и проверяет команды и время.
     *
     * @param id идентификатор матча
     * @param tournamentId идентификатор турнира
     * @param firstTeamId идентификатор первой команды
     * @param secondTeamId идентификатор второй команды
     * @param stadiumId идентификатор стадиона
     * @param refereeId идентификатор назначенного судьи или null
     * @param start время начала
     * @param end время окончания
     */
    public Match(
            long id, long tournamentId, long firstTeamId, long secondTeamId, long stadiumId,
            Long refereeId, Instant start, Instant end
    ) {
        if (firstTeamId == secondTeamId) {
            throw new IllegalArgumentException("MATCH_TEAMS_MUST_DIFFER");
        }
        if (!start.isBefore(end)) {
            throw new IllegalArgumentException("INVALID_MATCH_TIME");
        }
        this.id = id;
        this.tournamentId = tournamentId;
        this.firstTeamId = firstTeamId;
        this.secondTeamId = secondTeamId;
        this.stadiumId = stadiumId;
        this.refereeId = refereeId;
        this.start = start;
        this.end = end;
    }
}
