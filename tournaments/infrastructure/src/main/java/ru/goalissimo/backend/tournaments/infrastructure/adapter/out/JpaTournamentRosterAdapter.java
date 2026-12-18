package ru.goalissimo.backend.tournaments.infrastructure.adapter.out;

import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import ru.goalissimo.backend.tournaments.application.port.out.TournamentRosterOutPort;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.repository.TournamentRepository;

/**
 * Хранит утверждённые составы команд в PostgreSQL.
 */
@Repository
public class JpaTournamentRosterAdapter implements TournamentRosterOutPort {

    private final TournamentRepository tournaments;

    /**
     * Создаёт адаптер.
     */
    public JpaTournamentRosterAdapter(TournamentRepository tournaments) {
        this.tournaments = tournaments;
    }

    /**
     * Удерживает участие команды в турнире. Для участника возвращает размер состава.
     */
    @Override
    public Optional<Integer> playersPerTeam(long tournamentId, long teamId) {
        return tournaments.playersPerTeam(tournamentId, teamId);
    }

    @Override
    public List<Long> confirmedPlayers(long tournamentId, long teamId) {
        return tournaments.confirmedPlayers(tournamentId, teamId);
    }

    /**
     * Копирует состав под блокировкой и возвращает ID игроков по возрастанию.
     */
    @Override
    public List<Long> save(long tournamentId, long teamId) {
        return tournaments.copyRoster(tournamentId, teamId);
    }
}
