package ru.goalissimo.backend.tournaments.infrastructure.adapter.out;

import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import ru.goalissimo.backend.tournaments.application.dto.CreateTeamCommand;
import ru.goalissimo.backend.tournaments.application.dto.TeamDetails;
import ru.goalissimo.backend.tournaments.application.port.out.TeamSetupOutPort;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.entity.TeamEntity;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.repository.TeamRepository;

/**
 * Создаёт команды и подтверждает связи тренеров через Spring Data JPA.
 */
@Repository
public class JpaTeamSetupAdapter implements TeamSetupOutPort {

    private final TeamRepository teams;

    /**
     * Создаёт адаптер подготовки команд.
     */
    public JpaTeamSetupAdapter(TeamRepository teams) {
        this.teams = teams;
    }

    @Override
    public TeamDetails create(CreateTeamCommand command) {
        var team = teams.save(new TeamEntity(
                command.getTitle(), command.getDescription(), command.getLogoLink()));
        return new TeamDetails(team.getId(), team.getTitle(), team.getDescription(),
                team.getLogoLink());
    }

    @Override
    public boolean teamExists(long teamId) {
        return teams.existsById(teamId);
    }

    @Override
    public Optional<Long> findCoachId(long userId) {
        return teams.findCoachId(userId);
    }

    @Override
    @Transactional
    public void confirmCoach(long teamId, long coachId) {
        teams.confirmCoach(teamId, coachId);
    }
}
