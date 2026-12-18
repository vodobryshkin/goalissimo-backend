package ru.goalissimo.backend.tournaments.infrastructure.config;

import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import ru.goalissimo.backend.tournaments.application.dto.TeamRosterResult;
import ru.goalissimo.backend.tournaments.application.port.in.TeamRosterInPort;

/**
 * Удерживает блокировку команды до чтения результата или отката операции с составом.
 */
@Transactional(isolation = Isolation.READ_COMMITTED)
public class TransactionalTeamRoster implements TeamRosterInPort {

    private final TeamRosterInPort delegate;

    /**
     * Создаёт транзакционный входной порт.
     *
     * @param delegate прикладные сценарии управления составом
     */
    public TransactionalTeamRoster(TeamRosterInPort delegate) {
        this.delegate = delegate;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public TeamRosterResult get(long userId, long teamId) {
        return delegate.get(userId, teamId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public TeamRosterResult add(long userId, long teamId, long playerId) {
        return delegate.add(userId, teamId, playerId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public TeamRosterResult remove(long userId, long teamId, long playerId) {
        return delegate.remove(userId, teamId, playerId);
    }
}
