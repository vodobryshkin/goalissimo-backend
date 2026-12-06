package ru.goalissimo.backend.tournaments.infrastructure.dto.web;

import java.util.List;
import lombok.Data;

/**
 * Состав турнира и команды, доступные для добавления.
 */
@Data
public final class TournamentTeamsResponse {

    /**
     * Текущие участники турнира.
     */
    private final List<TournamentTeamResponse> participants;

    /**
     * Доступные команды. После начала турнира список пуст.
     */
    private final List<TournamentTeamResponse> availableTeams;
}
