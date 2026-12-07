package ru.goalissimo.backend.tournaments.application.dto;

import lombok.Data;
import ru.goalissimo.backend.tournaments.domain.model.MatchPlacement;
import ru.goalissimo.backend.tournaments.domain.model.StadiumDetails;

/**
 * Сохранённый матч с названиями команд и адресом площадки.
 */
@Data
public final class ScheduledMatch {

    private final long id;
    private final MatchPlacement placement;
    private final String firstTeamTitle;
    private final String secondTeamTitle;
    private final StadiumDetails stadium;
}
