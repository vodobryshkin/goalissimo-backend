package ru.goalissimo.backend.tournaments.infrastructure.adapter.out;

import org.springframework.stereotype.Repository;
import ru.goalissimo.backend.tournaments.application.port.out.SubmitTournamentApplicationOutPort;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.repository.TeamRepository;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.repository.TournamentApplicationRepository;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.repository.TournamentRepository;

/**
 * Проверяет право подачи заявки и сохраняет её в PostgreSQL.
 */
@Repository
public class JpaTournamentApplicationAdapter implements SubmitTournamentApplicationOutPort {

    private final TournamentRepository tournaments;
    private final TeamRepository teams;
    private final TournamentApplicationRepository applications;

    /**
     * Создаёт адаптер.
     */
    public JpaTournamentApplicationAdapter(
            TournamentRepository tournaments,
            TeamRepository teams,
            TournamentApplicationRepository applications
    ) {
        this.tournaments = tournaments;
        this.teams = teams;
        this.applications = applications;
    }

    @Override
    public boolean tournamentExists(long tournamentId) {
        return tournaments.lockTournamentKey(tournamentId).isPresent();
    }

    @Override
    public boolean isCoachOfTeam(long userId, long teamId) {
        return teams.lockCoachAssignment(userId, teamId).isPresent();
    }

    @Override
    public long saveIfAbsent(long tournamentId, long teamId) {
        // После конфликта новый запрос видит фиксацию параллельной заявки в READ COMMITTED.
        return applications.insertIfAbsent(tournamentId, teamId)
                .orElseGet(() -> applications.findApplicationId(tournamentId, teamId));
    }
}
