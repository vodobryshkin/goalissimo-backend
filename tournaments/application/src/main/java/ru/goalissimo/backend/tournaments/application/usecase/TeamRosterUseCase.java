package ru.goalissimo.backend.tournaments.application.usecase;

import ru.goalissimo.backend.tournaments.application.dto.TeamDetails;
import ru.goalissimo.backend.tournaments.application.dto.TeamRosterResult;
import ru.goalissimo.backend.tournaments.application.exception.TeamManagementException;
import ru.goalissimo.backend.tournaments.application.exception.TeamManagementException.Reason;
import ru.goalissimo.backend.tournaments.application.port.in.TeamRosterInPort;
import ru.goalissimo.backend.tournaments.application.port.out.TeamRosterOutPort;

/**
 * Читает и изменяет состав команды по запросу подтверждённого тренера.
 */
public final class TeamRosterUseCase implements TeamRosterInPort {

    private final TeamRosterOutPort teams;
    private final CoachTeamAccess access;

    /**
     * Создаёт сценарий работы с текущим составом.
     *
     * @param teams операции чтения и записи состава
     */
    public TeamRosterUseCase(TeamRosterOutPort teams) {
        this.teams = teams;
        this.access = new CoachTeamAccess(teams);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public TeamRosterResult get(long userId, long teamId) {
        return result(access.requireCoach(userId, teamId, false));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public TeamRosterResult add(long userId, long teamId, long playerId) {
        var team = access.requireCoach(userId, teamId, true);
        if (!teams.playerExists(playerId)) {
            throw new TeamManagementException(Reason.PLAYER_NOT_FOUND);
        }
        teams.addPlayer(teamId, playerId);
        return result(team);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public TeamRosterResult remove(long userId, long teamId, long playerId) {
        var team = access.requireCoach(userId, teamId, true);
        teams.removePlayer(teamId, playerId);
        return result(team);
    }

    private TeamRosterResult result(TeamDetails team) {
        long teamId = team.getId();
        return new TeamRosterResult(
                team, teams.findPlayers(teamId, true), teams.findPlayers(teamId, false));
    }
}
