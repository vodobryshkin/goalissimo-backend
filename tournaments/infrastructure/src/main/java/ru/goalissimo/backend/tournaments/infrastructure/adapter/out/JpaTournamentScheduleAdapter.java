package ru.goalissimo.backend.tournaments.infrastructure.adapter.out;

import java.util.List;
import org.springframework.stereotype.Repository;
import ru.goalissimo.backend.tournaments.application.dto.ScheduledMatch;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentScheduleOutPort;
import ru.goalissimo.backend.tournaments.domain.model.MatchPlacement;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.mapper.ScheduleMapper;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.repository.ScheduleRepository;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.repository.StadiumRepository;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.repository.TeamRepository;

/**
 * Сохраняет расписание и блокирует общие ресурсы на время его генерации.
 */
@Repository
public class JpaTournamentScheduleAdapter implements TournamentScheduleOutPort {

    private final ScheduleRepository schedule;
    private final TeamRepository teams;
    private final StadiumRepository stadiums;

    /**
     * Создаёт адаптер.
     */
    public JpaTournamentScheduleAdapter(
            ScheduleRepository schedule, TeamRepository teams, StadiumRepository stadiums
    ) {
        this.schedule = schedule;
        this.teams = teams;
        this.stadiums = stadiums;
    }

    @Override
    public void lockResources(List<Long> teamIds, List<Long> stadiumIds) {
        // Единый порядок блокировок исключает взаимную блокировку генераторов.
        teams.lockTeams(teamIds);
        stadiums.lockStadiums(stadiumIds);
    }

    @Override
    public List<MatchPlacement> findOccupied(
            long tournamentId, List<Long> teamIds, List<Long> stadiumIds
    ) {
        return schedule.findOccupied(tournamentId, teamIds, stadiumIds).stream()
                .map(ScheduleMapper::placement).toList();
    }

    @Override
    public void save(long tournamentId, List<MatchPlacement> matches) {
        for (MatchPlacement match : matches) {
            schedule.upsertMatch(tournamentId, match.getPair().getFirstTeamId(),
                    match.getPair().getSecondTeamId(), match.getStadiumId(),
                    match.getStart(), match.getEnd());
        }
    }

    @Override
    public List<ScheduledMatch> findAll(long tournamentId) {
        return schedule.findPublished(tournamentId).stream().map(ScheduleMapper::match).toList();
    }

    @Override
    public boolean isParticipant(long tournamentId, long userId) {
        return schedule.isParticipant(tournamentId, userId);
    }
}
