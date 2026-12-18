package ru.goalissimo.backend.matches.infrastructure.adapter.out;

import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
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
    private final JdbcClient jdbc;

    /**
     * Создаёт адаптер назначения судей.
     *
     * @param matches репозиторий матчей
     * @param jdbc доступ к профилям и ролям пользователей
     */
    public MatchRefereeAdapter(MatchRepository matches, JdbcClient jdbc) {
        this.matches = matches;
        this.jdbc = jdbc;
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
        // Блокировки удерживают профиль и найденную роль до фиксации назначения.
        return jdbc.sql(
                """
                SELECT EXISTS (
                    SELECT 1 FROM authorities a
                    WHERE a.user_id = r.user_id AND a.authority_title = 'ROLE_REFEREE'
                    FOR SHARE
                ) FROM referees r WHERE r.referee_id = :referee FOR SHARE
                """).param("referee", refereeId).query(Boolean.class).optional();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void assign(long matchId, int refereeId) {
        matches.assignReferee(matchId, refereeId);
    }
}
