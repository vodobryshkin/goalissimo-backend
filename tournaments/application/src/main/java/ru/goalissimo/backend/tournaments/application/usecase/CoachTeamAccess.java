package ru.goalissimo.backend.tournaments.application.usecase;

import ru.goalissimo.backend.tournaments.application.dto.TeamDetails;
import ru.goalissimo.backend.tournaments.application.exception.TeamManagementException;
import ru.goalissimo.backend.tournaments.application.exception.TeamManagementException.Reason;
import ru.goalissimo.backend.tournaments.application.port.out.TeamRosterOutPort;

final class CoachTeamAccess {

    private final TeamRosterOutPort teams;

    CoachTeamAccess(TeamRosterOutPort teams) {
        this.teams = teams;
    }

    TeamDetails requireCoach(long userId, long teamId, boolean forUpdate) {
        var team = teams.findTeam(teamId, forUpdate)
                .orElseThrow(() -> new TeamManagementException(Reason.TEAM_NOT_FOUND));
        if (!teams.isConfirmedCoach(teamId, userId)) {
            throw new TeamManagementException(Reason.TEAM_COACH_REQUIRED);
        }
        return team;
    }
}
