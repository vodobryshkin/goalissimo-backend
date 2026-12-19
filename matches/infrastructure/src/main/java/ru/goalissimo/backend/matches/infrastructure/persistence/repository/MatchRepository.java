package ru.goalissimo.backend.matches.infrastructure.persistence.repository;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.goalissimo.backend.matches.infrastructure.persistence.entity.MatchEntity;

/**
 * Репозиторий опубликованных матчей.
 */
public interface MatchRepository extends JpaRepository<MatchEntity, Long> {

    /** Ищет совпадение в названии турнира или любой из двух команд. */
    String TITLE_FILTER =
            """
            AND (:titlePattern = '' OR tournament.title ILIKE :titlePattern ESCAPE '\\'
                 OR firstTeam.title ILIKE :titlePattern ESCAPE '\\'
                 OR secondTeam.title ILIKE :titlePattern ESCAPE '\\')
            """;

    /**
     * Читает страницу ближайших матчей и определяет общее число записей.
     *
     * @param from нижняя граница времени начала
     * @param titlePattern шаблон названия турнира или команды либо пустая строка
     * @param pageable номер и размер страницы
     * @return страница опубликованных матчей с названиями для карточек
     */
    @Query(value =
            """
            SELECT m
            FROM MatchEntity m
            JOIN FETCH m.tournament tournament
            JOIN FETCH m.firstTeam firstTeam
            JOIN FETCH m.secondTeam secondTeam
            JOIN FETCH m.stadium
            WHERE m.start >= :earliestStart
            """ + TITLE_FILTER + "ORDER BY m.start, m.id", countQuery =
            """
            SELECT COUNT(m)
            FROM MatchEntity m
            JOIN m.tournament tournament
            JOIN m.firstTeam firstTeam
            JOIN m.secondTeam secondTeam
            WHERE m.start >= :earliestStart
            """ + TITLE_FILTER)
    Page<MatchEntity> findStartingFrom(
            @Param("earliestStart") Instant from, @Param("titlePattern") String titlePattern,
            Pageable pageable
    );

    /** Читает страницу завершённых матчей с подтверждённым счётом, от свежих к старым. */
    @EntityGraph(attributePaths = {"tournament", "firstTeam", "secondTeam", "stadium"})
    @Query(
            """
            SELECT m FROM MatchEntity m
            JOIN m.tournament tournament
            JOIN m.firstTeam firstTeam
            JOIN m.secondTeam secondTeam
            WHERE m.end <= :endedBy AND m.resultConfirmedAt IS NOT NULL
            """ + TITLE_FILTER + "ORDER BY m.end DESC, m.id DESC"
    )
    Page<MatchEntity> findResults(
            @Param("endedBy") Instant endedBy, @Param("titlePattern") String titlePattern,
            Pageable pageable
    );

    /** Читает карточку одного опубликованного матча. */
    @EntityGraph(attributePaths = {"tournament", "firstTeam", "secondTeam", "stadium"})
    @Query("SELECT m FROM MatchEntity m WHERE m.id = :matchId")
    Optional<MatchEntity> findDetailsById(@Param("matchId") long matchId);

    /** Блокирует строку матча на время записи событий или результата. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM MatchEntity m WHERE m.id = :matchId")
    Optional<MatchEntity> findForUpdate(@Param("matchId") long matchId);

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

    /**
     * Блокирует запись матча для согласования назначения с записью событий и счёта.
     *
     * @param matchId идентификатор матча
     * @return идентификатор пользователя-владельца или пустой результат для неизвестного матча
     */
    @Query(value =
            """
            SELECT o.user_id FROM matches m
            JOIN tournaments t ON t.tournament_id = m.tournament_id
            JOIN organizers o ON o.organizer_id = t.organizer_id
            WHERE m.match_id = ?1 FOR UPDATE OF m
            """, nativeQuery = true)
    Optional<Long> lockMatchOwner(long matchId);

    /**
     * Проверяет роль судьи, блокируя профиль и найденную роль до фиксации назначения.
     *
     * @param refereeId идентификатор профиля судьи
     * @return наличие роли судьи или пустой результат для неизвестного профиля
     */
    @Query(value =
            """
            SELECT EXISTS (
                SELECT 1 FROM authorities a
                WHERE a.user_id = r.user_id AND a.authority_title = 'ROLE_REFEREE'
                FOR SHARE
            ) FROM referees r WHERE r.referee_id = ?1 FOR SHARE
            """, nativeQuery = true)
    Optional<Boolean> findRefereeRole(int refereeId);

    /**
     * Заменяет судью, пропуская запись при повторном назначении того же профиля.
     *
     * @param matchId идентификатор заблокированного матча
     * @param refereeId идентификатор профиля судьи
     */
    @Modifying
    @Query(value =
            """
            UPDATE matches SET referee_id = ?2
            WHERE match_id = ?1 AND referee_id IS DISTINCT FROM ?2
            """, nativeQuery = true)
    void assignReferee(long matchId, int refereeId);

    /** Записывает счёт, исход и время подтверждения, если счёт или исход изменился. */
    @Modifying
    @Query(value =
            """
            UPDATE matches
            SET first_team_score = ?2, second_team_score = ?3, result = ?4, result_confirmed_at = ?5
            WHERE match_id = ?1 AND (
                first_team_score IS DISTINCT FROM ?2 OR second_team_score IS DISTINCT FROM ?3
                OR result IS DISTINCT FROM ?4
            )
            """, nativeQuery = true)
    void confirmResult(
            long matchId, int firstTeamScore, int secondTeamScore,
            String result, Instant confirmedAt
    );
}
