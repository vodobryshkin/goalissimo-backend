package ru.goalissimo.backend.tournaments.application.usecase;

import ru.goalissimo.backend.tournaments.application.dto.TournamentApplicationResult;
import ru.goalissimo.backend.tournaments.application.exception.TournamentApplicationForbiddenException;
import ru.goalissimo.backend.tournaments.application.exception.TournamentNotFoundException;
import ru.goalissimo.backend.tournaments.application.port.in.SubmitTournamentApplicationInPort;
import ru.goalissimo.backend.tournaments.application.port.out.SubmitTournamentApplicationOutPort;

/**
 * Сценарий регистрации заявки команды на участие в турнире.
 */
public class SubmitTournamentApplicationUseCase implements SubmitTournamentApplicationInPort {

    private final SubmitTournamentApplicationOutPort applications;

    /**
     * Создаёт сценарий подачи заявки тренером.
     *
     * @param applications проверки и сохранение заявки
     */
    public SubmitTournamentApplicationUseCase(SubmitTournamentApplicationOutPort applications) {
        this.applications = applications;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public TournamentApplicationResult submit(long userId, long tournamentId, long teamId) {
        if (!applications.tournamentExists(tournamentId)) {
            throw new TournamentNotFoundException();
        }
        if (!applications.isCoachOfTeam(userId, teamId)) {
            throw new TournamentApplicationForbiddenException();
        }

        long applicationId = applications.saveIfAbsent(tournamentId, teamId);
        return new TournamentApplicationResult(applicationId, tournamentId, teamId);
    }
}
