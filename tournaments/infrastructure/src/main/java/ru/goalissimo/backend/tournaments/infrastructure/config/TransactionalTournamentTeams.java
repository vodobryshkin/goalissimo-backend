package ru.goalissimo.backend.tournaments.infrastructure.config;

import java.util.List;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import ru.goalissimo.backend.tournaments.application.dto.TournamentTeam;
import ru.goalissimo.backend.tournaments.application.dto.TournamentTeamsResult;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentTeamsInPort;

/**
 * Задаёт границы транзакций для работы с составом турнира.
 */
public class TransactionalTournamentTeams implements TournamentTeamsInPort {

    private final TournamentTeamsInPort delegate;

    /**
     * Создаёт обёртку для прикладного сценария работы с составом.
     *
     * @param delegate прикладной сценарий
     */
    public TransactionalTournamentTeams(TournamentTeamsInPort delegate) {
        this.delegate = delegate;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public TournamentTeamsResult list(long userId, long tournamentId) {
        return delegate.list(userId, tournamentId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public List<TournamentTeam> add(long userId, long tournamentId, long teamId) {
        return delegate.add(userId, tournamentId, teamId);
    }
}
