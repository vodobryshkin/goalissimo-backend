package ru.goalissimo.backend.statistics.infrastructure.adapter.out;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import ru.goalissimo.backend.statistics.application.port.out.FindPlayerStatisticsOutPort;
import ru.goalissimo.backend.statistics.domain.model.PlayerStatistics;

/** Считает голы конкретного игрока одним запросом PostgreSQL. */
@Repository
public class JpaPlayerStatisticsAdapter implements FindPlayerStatisticsOutPort {

    private static final String FIND_PLAYER_STATISTICS =
            """
            SELECT p.player_id, (
                SELECT COUNT(*)
                FROM match_events e
                JOIN matches m ON m.match_id = e.match_id
                WHERE e.player_id = p.player_id
                  AND e.type = 'GOAL'
                  AND m.end_time <= :endedBy
                  AND m.result_confirmed_at IS NOT NULL
            ) AS goals
            FROM players p
            WHERE p.player_id = :playerId
            """;

    private final EntityManager entityManager;

    /**
     * Создаёт адаптер чтения статистики.
     *
     * @param entityManager доступ к JPA
     */
    public JpaPlayerStatisticsAdapter(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    /** {@inheritDoc} */
    @Override
    public Optional<PlayerStatistics> find(long playerId, Instant endedBy) {
        var row = (Tuple) entityManager.createNativeQuery(FIND_PLAYER_STATISTICS, Tuple.class)
                .setParameter("playerId", playerId)
                .setParameter("endedBy", endedBy)
                .getSingleResultOrNull();
        return Optional.ofNullable(row).map(value -> new PlayerStatistics(
                value.get("player_id", Long.class), value.get("goals", Long.class)));
    }
}
