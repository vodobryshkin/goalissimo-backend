package ru.goalissimo.backend.tournaments.application.usecase;

import ru.goalissimo.backend.tournaments.application.dto.CreateTournamentCommand;
import ru.goalissimo.backend.tournaments.application.dto.CreateTournamentResult;
import ru.goalissimo.backend.tournaments.application.exception.OrganizerProfileNotFoundException;
import ru.goalissimo.backend.tournaments.application.port.in.CreateTournamentInPort;
import ru.goalissimo.backend.tournaments.application.port.out.FindOrganizerOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.SaveTournamentOutPort;
import ru.goalissimo.backend.tournaments.domain.model.Tournament;

/**
 * Сценарий создания турнира для профиля организатора пользователя.
 */
public class CreateTournamentUseCase implements CreateTournamentInPort {

    private final FindOrganizerOutPort organizers;
    private final SaveTournamentOutPort tournaments;

    /**
     * Создаёт сценарий с портами поиска организатора и сохранения турнира.
     *
     * @param organizers поиск профиля организатора
     * @param tournaments сохранение турнира
     */
    public CreateTournamentUseCase(
            FindOrganizerOutPort organizers, SaveTournamentOutPort tournaments
    ) {
        this.organizers = organizers;
        this.tournaments = tournaments;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public CreateTournamentResult create(long userId, CreateTournamentCommand command) {
        long organizerId = organizers.findIdByUserId(userId)
                .orElseThrow(OrganizerProfileNotFoundException::new);
        var tournament = new Tournament(
                organizerId,
                command.getTitle(),
                command.getDescription(),
                command.getPlayersPerTeam(),
                command.getPlannedTeamCount(),
                command.getFormat(),
                command.getGroupCount(),
                command.getStartDate()
        );

        long tournamentId = tournaments.save(tournament);
        return new CreateTournamentResult(tournamentId, tournament);
    }
}
