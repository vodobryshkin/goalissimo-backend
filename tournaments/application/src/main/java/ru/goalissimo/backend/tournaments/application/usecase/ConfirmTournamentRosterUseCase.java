package ru.goalissimo.backend.tournaments.application.usecase;

import ru.goalissimo.backend.tournaments.application.dto.TournamentRosterResult;
import ru.goalissimo.backend.tournaments.application.exception.TeamManagementException;
import ru.goalissimo.backend.tournaments.application.exception.TeamManagementException.Reason;
import ru.goalissimo.backend.tournaments.application.port.in.ConfirmTournamentRosterInPort;
import ru.goalissimo.backend.tournaments.application.port.out.TeamRosterOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentRosterOutPort;

/**
 * Утверждает текущий состав команды для выбранного турнира.
 */
public final class ConfirmTournamentRosterUseCase implements ConfirmTournamentRosterInPort {

    private final TeamRosterOutPort teams;
    private final CoachTeamAccess access;
    private final TournamentRosterOutPort confirmations;

    /**
     * Создаёт сценарий сохранения снимка.
     *
     * @param teams доступ к команде и текущему составу
     * @param confirmations доступ к участию и снимку состава
     */
    public ConfirmTournamentRosterUseCase(
            TeamRosterOutPort teams, TournamentRosterOutPort confirmations
    ) {
        this.teams = teams;
        this.access = new CoachTeamAccess(teams);
        this.confirmations = confirmations;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public TournamentRosterResult confirm(long userId, long tournamentId, long teamId) {
        access.requireCoach(userId, teamId, true);
        int minimum = confirmations.playersPerTeam(tournamentId, teamId)
                .orElseThrow(() ->
                        new TeamManagementException(Reason.TOURNAMENT_TEAM_NOT_PARTICIPATING));
        var saved = confirmations.confirmedPlayers(tournamentId, teamId);
        if (!saved.isEmpty()) {
            return new TournamentRosterResult(tournamentId, teamId, saved);
        }
        if (teams.findPlayers(teamId, true).size() < minimum) {
            throw new TeamManagementException(Reason.TEAM_ROSTER_TOO_SMALL);
        }
        return new TournamentRosterResult(
                tournamentId, teamId, confirmations.save(tournamentId, teamId));
    }
}
