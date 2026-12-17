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

    /** Удаляет событие только из указанного матча. */
    long deleteByMatchIdAndId(long matchId, long eventId);

    /** Проверяет владельца турнира и назначенного судью с учётом ролей из JWT. */
    @Query(value =
            """
            SELECT EXISTS (
                SELECT 1 FROM matches m
                JOIN tournaments t ON t.tournament_id = m.tournament_id
                JOIN organizers o ON o.organizer_id = t.organizer_id
                LEFT JOIN referees r ON r.referee_id = m.referee_id
                WHERE m.match_id = ?1 AND (
                    (?3 AND o.user_id = ?2) OR (?4 AND r.user_id = ?2)
                )
            )
            """, nativeQuery = true)
    boolean canEdit(long matchId, long userId, boolean organizer, boolean referee);

    /** Ищет игрока в подтверждённом составе одной из команд матча. */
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
}
