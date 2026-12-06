package ru.goalissimo.backend.tournaments.application.dto;

import java.time.LocalDate;
import lombok.Data;
import ru.goalissimo.backend.tournaments.domain.model.TournamentFormat;

/**
 * Параметры нового турнира. Описание и дата начала могут отсутствовать.
 */
@Data
public final class CreateTournamentCommand {

    private final String title;
    private final String description;
    private final int playersPerTeam;
    private final Integer plannedTeamCount;
    private final TournamentFormat format;
    private final Integer groupCount;
    private final LocalDate startDate;
}
