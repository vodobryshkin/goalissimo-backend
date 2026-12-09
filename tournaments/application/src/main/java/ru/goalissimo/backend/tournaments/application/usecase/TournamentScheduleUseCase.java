package ru.goalissimo.backend.tournaments.application.usecase;

import java.util.List;
import java.util.stream.Stream;
import ru.goalissimo.backend.tournaments.application.dto.ScheduledMatch;
import ru.goalissimo.backend.tournaments.application.exception.OrganizerProfileNotFoundException;
import ru.goalissimo.backend.tournaments.application.exception.ScheduleAccessException;
import ru.goalissimo.backend.tournaments.application.exception.ScheduleAccessException.Reason;
import ru.goalissimo.backend.tournaments.application.exception.TournamentNotFoundException;
import ru.goalissimo.backend.tournaments.application.port.in.FindConfirmedTournamentDrawInPort;
import ru.goalissimo.backend.tournaments.application.port.in.FindTournamentStadiumsInPort;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentScheduleInPort;
import ru.goalissimo.backend.tournaments.application.port.out.FindOrganizerOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentScheduleOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentTeamsOutPort;
import ru.goalissimo.backend.tournaments.domain.model.ScheduleVenue;
import ru.goalissimo.backend.tournaments.domain.service.SchedulePlanner;

/**
 * Строит расписание по подтверждённой жеребьёвке и проверяет доступ к матчам.
 */
public final class TournamentScheduleUseCase implements TournamentScheduleInPort {

    private final FindOrganizerOutPort organizers;
    private final TournamentTeamsOutPort tournaments;
    private final FindConfirmedTournamentDrawInPort draws;
    private final FindTournamentStadiumsInPort stadiums;
    private final TournamentScheduleOutPort matches;
    private final SchedulePlanner planner;

    /**
     * Создаёт сценарии расписания турнира.
     *
     * @param organizers поиск профиля организатора
     * @param tournaments чтение и блокировка турнира
     * @param draws чтение утверждённой жеребьёвки
     * @param stadiums чтение доступности площадок
     * @param matches запись расписания и чтение занятости
     * @param planner построение расписания
     */
    public TournamentScheduleUseCase(
            FindOrganizerOutPort organizers, TournamentTeamsOutPort tournaments,
            FindConfirmedTournamentDrawInPort draws, FindTournamentStadiumsInPort stadiums,
            TournamentScheduleOutPort matches, SchedulePlanner planner
    ) {
        this.organizers = organizers;
        this.tournaments = tournaments;
        this.draws = draws;
        this.stadiums = stadiums;
        this.matches = matches;
        this.planner = planner;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<ScheduledMatch> generate(long userId, long tournamentId, int durationMinutes) {
        long organizerId = organizers.findIdByUserId(userId)
                .orElseThrow(OrganizerProfileNotFoundException::new);
        tournaments.findTournamentForUpdate(tournamentId)
                .orElseThrow(TournamentNotFoundException::new).checkOrganizer(organizerId);
        var draw = draws.findConfirmed(tournamentId)
                .orElseThrow(() -> new ScheduleAccessException(Reason.SCHEDULE_DRAW_REQUIRED));
        var pairs = SchedulePlanner.fixtures(draw.getLayout());
        var venues = stadiums.findForScheduling(tournamentId).stream()
                .filter(stadium -> !stadium.getWindows().isEmpty())
                .map(stadium -> new ScheduleVenue(stadium.getStadiumId(), stadium.getWindows()))
                .toList();
        var teamIds = pairs.stream()
                .flatMap(pair -> Stream.of(pair.getFirstTeamId(), pair.getSecondTeamId()))
                .distinct().sorted().toList();
        var stadiumIds = venues.stream().map(ScheduleVenue::getStadiumId).sorted().toList();
        matches.lockResources(teamIds, stadiumIds);
        var occupied = matches.findOccupied(tournamentId, teamIds, stadiumIds);
        var scheduled = planner.plan(pairs, venues, occupied, durationMinutes);
        matches.save(tournamentId, scheduled);
        return matches.findAll(tournamentId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<ScheduledMatch> list(long userId, long tournamentId) {
        var tournament = tournaments.findTournament(tournamentId)
                .orElseThrow(TournamentNotFoundException::new);
        boolean owner = organizers.findIdByUserId(userId)
                .filter(id -> id == tournament.getOrganizerId()).isPresent();
        if (!owner && !matches.isParticipant(tournamentId, userId)) {
            throw new ScheduleAccessException(Reason.SCHEDULE_ACCESS_DENIED);
        }
        return matches.findAll(tournamentId);
    }
}
