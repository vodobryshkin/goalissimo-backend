package ru.goalissimo.backend.tournaments.application.usecase;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import ru.goalissimo.backend.tournaments.application.dto.TournamentTeam;
import ru.goalissimo.backend.tournaments.application.exception.DrawStateException;
import ru.goalissimo.backend.tournaments.application.exception.DrawStateException.Reason;
import ru.goalissimo.backend.tournaments.application.exception.OrganizerProfileNotFoundException;
import ru.goalissimo.backend.tournaments.application.exception.TournamentNotFoundException;
import ru.goalissimo.backend.tournaments.application.exception.TournamentTeamNotParticipatingException;
import ru.goalissimo.backend.tournaments.application.port.in.RemoveTournamentTeamInPort;
import ru.goalissimo.backend.tournaments.application.port.out.FindOrganizerOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.RemoveTournamentTeamOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentTeamsOutPort;

/**
 * Сценарий подтверждённого удаления команды из турнира до его начала.
 */
public class RemoveTournamentTeamUseCase implements RemoveTournamentTeamInPort {

    private final FindOrganizerOutPort organizers;
    private final TournamentTeamsOutPort teams;
    private final RemoveTournamentTeamOutPort removals;
    private final Clock clock;

    /**
     * Создаёт сценарий удаления команды из турнира.
     *
     * @param organizers поиск профиля организатора
     * @param teams чтение турнира и его состава
     * @param removals удаление связи команды с турниром
     * @param clock часы для определения текущей даты
     */
    public RemoveTournamentTeamUseCase(
            FindOrganizerOutPort organizers, TournamentTeamsOutPort teams,
            RemoveTournamentTeamOutPort removals, Clock clock
    ) {
        this.organizers = organizers;
        this.teams = teams;
        this.removals = removals;
        this.clock = clock;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<TournamentTeam> remove(long userId, long tournamentId, long teamId) {
        long organizerId = organizers.findIdByUserId(userId)
                .orElseThrow(OrganizerProfileNotFoundException::new);
        var tournament = teams.findTournamentForUpdate(tournamentId)
                .orElseThrow(TournamentNotFoundException::new);
        tournament.checkParticipantChangeAllowed(organizerId, LocalDate.now(clock));
        if (teams.isDrawConfirmed(tournamentId)) {
            throw new DrawStateException(Reason.DRAW_ALREADY_CONFIRMED);
        }

        if (!removals.removeParticipant(tournamentId, teamId)) {
            throw new TournamentTeamNotParticipatingException();
        }
        return List.copyOf(teams.findParticipants(tournamentId));
    }
}
