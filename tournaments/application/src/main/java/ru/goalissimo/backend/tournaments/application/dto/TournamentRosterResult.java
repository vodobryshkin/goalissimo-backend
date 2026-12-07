package ru.goalissimo.backend.tournaments.application.dto;

import java.util.List;
import lombok.Data;

/**
 * Сохранённый список футболистов команды для турнира.
 */
@Data
public final class TournamentRosterResult {

    private final long tournamentId;
    private final long teamId;
    private final List<Long> playerIds;
}
