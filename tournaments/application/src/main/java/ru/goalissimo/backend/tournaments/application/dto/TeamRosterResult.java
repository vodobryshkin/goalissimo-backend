package ru.goalissimo.backend.tournaments.application.dto;

import java.util.List;
import lombok.Data;

/**
 * Сведения о команде, её футболисты и доступные кандидаты.
 */
@Data
public final class TeamRosterResult {

    private final TeamDetails team;
    private final List<TeamPlayer> players;
    private final List<TeamPlayer> availablePlayers;
}
