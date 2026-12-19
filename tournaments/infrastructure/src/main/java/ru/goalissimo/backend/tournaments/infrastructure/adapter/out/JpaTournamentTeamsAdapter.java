package ru.goalissimo.backend.tournaments.infrastructure.adapter.out;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import ru.goalissimo.backend.tournaments.application.dto.TournamentTeam;
import ru.goalissimo.backend.tournaments.application.dto.TournamentTeamsResult;
import ru.goalissimo.backend.tournaments.application.exception.TournamentTeamNotFoundException;
import ru.goalissimo.backend.tournaments.application.port.out.RemoveTournamentTeamOutPort;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentTeamsOutPort;
import ru.goalissimo.backend.tournaments.domain.model.Tournament;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.entity.TournamentEntity;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.repository.TeamRepository;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.repository.TournamentRepository;

/**
 * Читает турнир и сохраняет его состав в PostgreSQL.
 */
@Repository
public class JpaTournamentTeamsAdapter
        implements TournamentTeamsOutPort, RemoveTournamentTeamOutPort {

    private final TournamentRepository tournaments;
    private final TeamRepository teams;

    /**
     * Создаёт адаптер.
     */
    public JpaTournamentTeamsAdapter(TournamentRepository tournaments, TeamRepository teams) {
        this.tournaments = tournaments;
        this.teams = teams;
    }

    @Override
    public Optional<Tournament> findTournament(long tournamentId) {
        return tournaments.findById(tournamentId).map(TournamentEntity::toModel);
    }

    @Override
    public Optional<Tournament> findTournamentForUpdate(long tournamentId) {
        return tournaments.lockForUpdate(tournamentId).map(TournamentEntity::toModel);
    }

    @Override
    public boolean isDrawConfirmed(long tournamentId) {
        return tournaments.isDrawConfirmed(tournamentId);
    }

    @Override
    public TournamentTeamsResult findSelection(long tournamentId) {
        List<TournamentTeam> participants = new ArrayList<>();
        List<TournamentTeam> available = new ArrayList<>();
        for (var row : teams.findSelection(tournamentId)) {
            var group = row.getParticipates() ? participants : available;
            group.add(new TournamentTeam(row.getTeamId(), row.getTitle()));
        }
        return new TournamentTeamsResult(participants, available);
    }

    @Override
    public List<TournamentTeam> findParticipants(long tournamentId) {
        return teams.findParticipants(tournamentId);
    }

    @Override
    public void addParticipantIfAbsent(long tournamentId, long teamId) {
        if (!tournaments.addParticipant(tournamentId, teamId)) {
            throw new TournamentTeamNotFoundException();
        }
    }

    @Override
    public boolean removeParticipant(long tournamentId, long teamId) {
        return tournaments.removeParticipant(tournamentId, teamId) == 1;
    }
}
