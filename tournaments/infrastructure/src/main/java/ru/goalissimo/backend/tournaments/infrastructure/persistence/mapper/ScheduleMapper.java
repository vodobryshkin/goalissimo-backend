package ru.goalissimo.backend.tournaments.infrastructure.persistence.mapper;

import ru.goalissimo.backend.tournaments.application.dto.ScheduledMatch;
import ru.goalissimo.backend.tournaments.domain.model.MatchPair;
import ru.goalissimo.backend.tournaments.domain.model.MatchPlacement;
import ru.goalissimo.backend.tournaments.domain.model.StadiumDetails;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.repository.PlacementRow;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.repository.ScheduledMatchRow;

/**
 * Преобразует строки расписания в модели матчей.
 */
public final class ScheduleMapper {

    private ScheduleMapper() {
        // Преобразования не требуют состояния.
    }

    /**
     * Возвращает пару команд, площадку и время матча.
     */
    public static MatchPlacement placement(PlacementRow row) {
        var pair = new MatchPair(row.getFirstTeamId(), row.getSecondTeamId());
        return new MatchPlacement(pair, row.getStadiumId(), row.getStartTime(), row.getEndTime());
    }

    /**
     * Возвращает матч для просмотра расписания.
     */
    public static ScheduledMatch match(ScheduledMatchRow row) {
        var stadium = new StadiumDetails(row.getTitle(), row.getCity(),
                row.getAddress(), row.getCapacity());
        return new ScheduledMatch(row.getMatchId(), placement(row),
                row.getFirstTeamTitle(), row.getSecondTeamTitle(), stadium);
    }
}
