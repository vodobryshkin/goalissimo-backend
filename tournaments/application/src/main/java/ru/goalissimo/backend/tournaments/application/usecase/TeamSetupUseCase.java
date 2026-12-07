package ru.goalissimo.backend.tournaments.application.usecase;

import ru.goalissimo.backend.tournaments.application.dto.CreateTeamCommand;
import ru.goalissimo.backend.tournaments.application.dto.TeamDetails;
import ru.goalissimo.backend.tournaments.application.exception.OrganizerProfileNotFoundException;
import ru.goalissimo.backend.tournaments.application.exception.TeamManagementException;
import ru.goalissimo.backend.tournaments.application.exception.TeamManagementException.Reason;
import ru.goalissimo.backend.tournaments.application.port.in.TeamSetupInPort;
import ru.goalissimo.backend.tournaments.application.port.out.FindOrganizerOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.TeamSetupOutPort;

/**
 * Создаёт команды и подтверждает связи тренеров по запросу организатора.
 */
public final class TeamSetupUseCase implements TeamSetupInPort {

    private final FindOrganizerOutPort organizers;
    private final TeamSetupOutPort teams;

    /**
     * Создаёт сценарий подготовки команд.
     *
     * @param organizers поиск профиля организатора
     * @param teams операции с командами и тренерами
     */
    public TeamSetupUseCase(FindOrganizerOutPort organizers, TeamSetupOutPort teams) {
        this.organizers = organizers;
        this.teams = teams;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public TeamDetails create(long userId, CreateTeamCommand command) {
        requireOrganizer(userId);
        return teams.create(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void confirmCoach(long userId, long teamId, long coachUserId) {
        requireOrganizer(userId);
        if (!teams.teamExists(teamId)) {
            throw new TeamManagementException(Reason.TEAM_NOT_FOUND);
        }
        long coachId = teams.findCoachId(coachUserId)
                .orElseThrow(() -> new TeamManagementException(Reason.COACH_NOT_FOUND));
        teams.confirmCoach(teamId, coachId);
    }

    private void requireOrganizer(long userId) {
        organizers.findIdByUserId(userId).orElseThrow(OrganizerProfileNotFoundException::new);
    }
}
