package ru.goalissimo.backend.matches.infrastructure.persistence.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ru.goalissimo.backend.matches.infrastructure.persistence.entity.MatchEventEntity;

/**
 * Репозиторий событий опубликованных матчей.
 */
public interface MatchEventRepository extends JpaRepository<MatchEventEntity, Long> {

    /**
     * Читает события матча вместе со связанными игроками.
     *
     * @param matchId идентификатор матча
     * @return события по возрастанию идентификатора
     */
    @EntityGraph(attributePaths = "player")
    List<MatchEventEntity> findAllByMatchIdOrderByIdAsc(long matchId);

    /**
     * Читает событие и его игрока по идентификаторам матча и события.
     *
     * @param matchId идентификатор матча
     * @param eventId идентификатор события
     * @return найденное событие или пустой Optional
     */
    @EntityGraph(attributePaths = "player")
    Optional<MatchEventEntity> findByMatchIdAndId(long matchId, long eventId);

    /**
     * Удаляет событие только из указанного матча.
     */
    long deleteByMatchIdAndId(long matchId, long eventId);

    /**
     * Ищет игрока в подтверждённом составе одной из команд матча.
     */
    @Query(value =
            """
            SELECT EXISTS (
                SELECT 1 FROM matches m
                JOIN tournament_team_roster_players roster ON roster.tournament_id = m.tournament_id
                WHERE m.match_id = ?1 AND roster.player_id = ?2
                    AND roster.team_id IN (m.first_team_id, m.second_team_id)
            )
            """, nativeQuery = true)
    boolean isRosterPlayer(long matchId, long playerId);

    /**
     * Считает голы по составам команд матча. Автогол засчитывается сопернику.
     */
    @Query(value =
            """
            WITH goals AS (
                SELECT m.first_team_id, m.second_team_id,
                    CASE
                        WHEN home.player_id IS NOT NULL AND away.player_id IS NULL THEN
                            CASE WHEN e.type = 'GOAL' THEN m.first_team_id ELSE m.second_team_id END
                        WHEN away.player_id IS NOT NULL AND home.player_id IS NULL THEN
                            CASE WHEN e.type = 'GOAL' THEN m.second_team_id ELSE m.first_team_id END
                    END AS scoring_team_id
                FROM match_events e
                JOIN matches m ON m.match_id = e.match_id
                LEFT JOIN tournament_team_roster_players home
                    ON home.tournament_id = m.tournament_id
                    AND home.team_id = m.first_team_id AND home.player_id = e.player_id
                LEFT JOIN tournament_team_roster_players away
                    ON away.tournament_id = m.tournament_id
                    AND away.team_id = m.second_team_id AND away.player_id = e.player_id
                WHERE e.match_id = ?1 AND e.type IN ('GOAL', 'OWN_GOAL')
            )
            SELECT COUNT(*) FILTER (WHERE scoring_team_id = first_team_id) AS "firstTeamGoals",
                   COUNT(*) FILTER (WHERE scoring_team_id = second_team_id) AS "secondTeamGoals",
                   COUNT(*) FILTER (WHERE scoring_team_id IS NULL) AS "unresolvedGoals"
            FROM goals
            """, nativeQuery = true)
    GoalCounts countGoals(long matchId);

    /**
     * Результат SQL-подсчёта голов.
     */
    interface GoalCounts {

        /**
         * Возвращает число голов первой команды.
         */
        long getFirstTeamGoals();

        /**
         * Возвращает число голов второй команды.
         */
        long getSecondTeamGoals();

        /**
         * Возвращает число голов без однозначной команды.
         */
        long getUnresolvedGoals();
    }
}
