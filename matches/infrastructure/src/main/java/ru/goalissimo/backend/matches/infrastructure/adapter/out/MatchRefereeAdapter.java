package ru.goalissimo.backend.matches.infrastructure.adapter.out;

import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import ru.goalissimo.backend.matches.application.port.out.MatchRefereeOutPort;
import ru.goalissimo.backend.matches.infrastructure.persistence.repository.MatchRepository;

/**
 * Сохраняет назначения матчей с проверкой актуальной роли в PostgreSQL.
 */
@Repository
public class MatchRefereeAdapter implements MatchRefereeOutPort {

    private final MatchRepository matches;

    /**
     * Создаёт адаптер назначения судей.
     *
     * @param matches репозиторий матчей
     */
    public MatchRefereeAdapter(MatchRepository matches) {
        this.matches = matches;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public void inWriteTransaction(Runnable operation) {
        operation.run();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<Long> lockMatchOwner(long matchId) {
        return matches.lockMatchOwner(matchId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<Boolean> findRefereeRole(int refereeId) {
        return matches.findRefereeRole(refereeId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void assign(long matchId, int refereeId) {
        matches.assignReferee(matchId, refereeId);
    }
}
