package ru.goalissimo.backend.tournaments.infrastructure.dto.web;

import java.util.List;
import lombok.Data;

/**
 * Подтверждение сохранения состава команды для турнира.
 */
@Data
public final class TournamentRosterResponse {

    /**
     * Идентификатор турнира.
     */
    private final long tournamentId;

    /**
     * Идентификатор команды.
     */
    private final long teamId;

    /**
     * Идентификаторы утверждённых футболистов.
     */
    private final List<Long> playerIds;
}
