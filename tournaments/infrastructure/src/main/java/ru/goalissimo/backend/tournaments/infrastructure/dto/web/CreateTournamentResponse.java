package ru.goalissimo.backend.tournaments.infrastructure.dto.web;

import java.time.LocalDate;
import lombok.Data;
import ru.goalissimo.backend.tournaments.domain.model.TournamentFormat;

/**
 * Идентификатор и параметры созданного футбольного турнира.
 */
@Data
public final class CreateTournamentResponse {

    private final long id;
    private final String title;
    private final String description;
    private final int playersPerTeam;
    private final int plannedTeamCount;
    private final TournamentFormat format;
    private final Integer groupCount;
    private final LocalDate startDate;
}
