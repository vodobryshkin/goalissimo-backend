package ru.goalissimo.backend.tournaments.application.usecase;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import ru.goalissimo.backend.tournaments.application.dto.TournamentTeam;
import ru.goalissimo.backend.tournaments.application.dto.TournamentTeamsResult;
import ru.goalissimo.backend.tournaments.application.exception.DrawStateException;
import ru.goalissimo.backend.tournaments.application.exception.DrawStateException.Reason;
import ru.goalissimo.backend.tournaments.application.exception.OrganizerProfileNotFoundException;
import ru.goalissimo.backend.tournaments.application.exception.TournamentNotFoundException;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentTeamsInPort;
import ru.goalissimo.backend.tournaments.application.port.out.FindOrganizerOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentTeamsOutPort;

/**
 * Сценарии просмотра состава турнира и добавления команды.
 */
public class TournamentTeamsUseCase implements TournamentTeamsInPort {

    private final FindOrganizerOutPort organizers;
    private final TournamentTeamsOutPort teams;
    private final Clock clock;

    /**
     * Создаёт сценарии работы с командами турнира.
     *
     * @param organizers поиск профиля организатора
     * @param teams чтение турнира и сохранение состава
     * @param clock часы для определения текущей даты
     */
    public TournamentTeamsUseCase(
            FindOrganizerOutPort organizers, TournamentTeamsOutPort teams, Clock clock
    ) {
        this.organizers = organizers;
        this.teams = teams;
        this.clock = clock;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public TournamentTeamsResult list(long userId, long tournamentId) {
        long organizerId = organizerId(userId);
        var tournament = teams.findTournament(tournamentId)
                .orElseThrow(TournamentNotFoundException::new);
        tournament.checkOrganizer(organizerId);

        if (tournament.hasStartedBy(LocalDate.now(clock)) || teams.isDrawConfirmed(tournamentId)) {
            return new TournamentTeamsResult(teams.findParticipants(tournamentId), List.of());
        }
        return teams.findSelection(tournamentId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<TournamentTeam> add(long userId, long tournamentId, long teamId) {
        long organizerId = organizerId(userId);
        var tournament = teams.findTournamentForUpdate(tournamentId)
                .orElseThrow(TournamentNotFoundException::new);
        tournament.checkParticipantChangeAllowed(organizerId, LocalDate.now(clock));
        if (teams.isDrawConfirmed(tournamentId)) {
            throw new DrawStateException(Reason.DRAW_ALREADY_CONFIRMED);
        }

        teams.addParticipantIfAbsent(tournamentId, teamId);
        return List.copyOf(teams.findParticipants(tournamentId));
    }

    private long organizerId(long userId) {
        return organizers.findIdByUserId(userId)
                .orElseThrow(OrganizerProfileNotFoundException::new);
    }
}
