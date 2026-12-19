package ru.goalissimo.backend.tournaments.infrastructure.adapter.out;

import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import ru.goalissimo.backend.tournaments.application.dto.TeamDetails;
import ru.goalissimo.backend.tournaments.application.dto.TeamPlayer;
import ru.goalissimo.backend.tournaments.application.port.out.TeamRosterOutPort;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.repository.TeamRepository;

/**
 * Хранит составы команд в PostgreSQL.
 */
@Repository
public class JpaTeamRosterAdapter implements TeamRosterOutPort {

    private final TeamRepository teams;

    /**
     * Создаёт адаптер.
     */
    public JpaTeamRosterAdapter(TeamRepository teams) {
        this.teams = teams;
    }

    /**
     * Загружает команду. При изменении состава блокирует её строку до завершения транзакции.
     */
    @Override
    public Optional<TeamDetails> findTeam(long teamId, boolean forUpdate) {
        var teamResult = forUpdate ? teams.lockRoster(teamId) : teams.findById(teamId);
        return teamResult.map(team -> new TeamDetails(
                team.getId(), team.getTitle(), team.getDescription(), team.getLogoLink()));
    }

    @Override
    public boolean isConfirmedCoach(long teamId, long userId) {
        return teams.isConfirmedCoach(teamId, userId);
    }

    @Override
    public List<TeamPlayer> findPlayers(long teamId, boolean assigned) {
        return teams.findPlayers(teamId, assigned);
    }

    @Override
    public boolean playerExists(long playerId) {
        return teams.playerExists(playerId);
    }

    @Override
    public void addPlayer(long teamId, long playerId) {
        teams.addPlayer(teamId, playerId);
    }

    @Override
    public void removePlayer(long teamId, long playerId) {
        teams.removePlayer(teamId, playerId);
    }
}
