package ru.goalissimo.backend.statistics.infrastructure.adapter.out;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import ru.goalissimo.backend.statistics.application.port.out.FindTeamStatisticsOutPort;
import ru.goalissimo.backend.statistics.domain.model.TeamStatistics;

/** Считает статистику конкретной команды одним запросом PostgreSQL. */
@Repository
public class JpaTeamStatisticsAdapter implements FindTeamStatisticsOutPort {

    private static final String FIND_TEAM_STATISTICS =
            """
            WITH totals AS (
                SELECT t.team_id,
                       COUNT(m.match_id) AS played,
                       COUNT(m.match_id) FILTER (
                           WHERE (m.first_team_id = t.team_id AND m.result IN (
                               'FIRST_TEAM_WIN_REGULATION',
                               'FIRST_TEAM_WIN_EXTRA_TIME',
                               'FIRST_TEAM_WIN_PENALTIES'
                           )) OR (m.second_team_id = t.team_id AND m.result IN (
                               'SECOND_TEAM_WIN_REGULATION',
                               'SECOND_TEAM_WIN_EXTRA_TIME',
                               'SECOND_TEAM_WIN_PENALTIES'
                           ))
                       ) AS wins
                FROM teams t
                LEFT JOIN matches m
                    ON (m.first_team_id = t.team_id OR m.second_team_id = t.team_id)
                   AND m.end_time <= :endedBy
                   AND m.result_confirmed_at IS NOT NULL
                   AND m.result IS NOT NULL
                WHERE t.team_id = :teamId
                GROUP BY t.team_id
            )
            SELECT team_id, played, wins,
                   ROUND(100.0 * wins / NULLIF(played, 0), 2) AS win_percent
            FROM totals
            """;

    private final EntityManager entityManager;

    /**
     * Создаёт адаптер чтения статистики.
     *
     * @param entityManager доступ к JPA
     */
    public JpaTeamStatisticsAdapter(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    /** {@inheritDoc} */
    @Override
    public Optional<TeamStatistics> find(long teamId, Instant endedBy) {
        var row = (Tuple) entityManager.createNativeQuery(FIND_TEAM_STATISTICS, Tuple.class)
                .setParameter("teamId", teamId)
                .setParameter("endedBy", endedBy)
                .getSingleResultOrNull();
        return Optional.ofNullable(row).map(value -> new TeamStatistics(
                value.get("team_id", Long.class),
                value.get("played", Long.class),
                value.get("wins", Long.class),
                value.get("win_percent", BigDecimal.class)));
    }
}
