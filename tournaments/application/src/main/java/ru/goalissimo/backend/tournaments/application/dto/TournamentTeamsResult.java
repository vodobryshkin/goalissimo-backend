package ru.goalissimo.backend.tournaments.application.dto;

import java.util.List;
import lombok.Data;

/**
 * Текущий состав турнира и команды, доступные для добавления.
 */
@Data
public final class TournamentTeamsResult {

    private final List<TournamentTeam> participants;
    private final List<TournamentTeam> availableTeams;

    /**
     * Создаёт результат выбора команд турнира.
     *
     * @param participants текущий состав, пустой список означает отсутствие участников
     * @param availableTeams команды, которые можно добавить, или пустой список
     */
    public TournamentTeamsResult(
            List<TournamentTeam> participants, List<TournamentTeam> availableTeams
    ) {
        this.participants = List.copyOf(participants);
        this.availableTeams = List.copyOf(availableTeams);
    }
}
