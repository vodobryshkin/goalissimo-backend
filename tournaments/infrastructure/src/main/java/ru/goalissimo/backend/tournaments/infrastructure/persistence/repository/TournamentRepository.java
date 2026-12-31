package ru.goalissimo.backend.tournaments.infrastructure.persistence.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.entity.TournamentEntity;

/**
 * Репозиторий турниров, их участников и утверждённых составов.
 */
public interface TournamentRepository extends JpaRepository<TournamentEntity, Long> {

    /**
     * Имя параметра идентификатора турнира.
     */
    String TOURNAMENT_ID_PARAM = "tournamentId";

    /** Читает все турниры с устойчивым порядком и пагинацией в базе. */
    @Query(value =
            """
            SELECT t.* FROM tournaments t
            ORDER BY t.start_date DESC NULLS LAST, t.tournament_id DESC
            """, countQuery = "SELECT COUNT(*) FROM tournaments", nativeQuery = true)
    Page<TournamentEntity> findCatalog(Pageable pageable);

    /** Общий отбор турниров пользователя для выборки страницы и подсчёта её размера. */
    String MY_TOURNAMENTS =
            """
            FROM tournaments t
            WHERE t.organizer_id IN (SELECT organizer_id FROM organizers WHERE user_id = :userId)
               OR t.tournament_id IN (
                    SELECT r.tournament_id
                    FROM players p JOIN tournament_team_roster_players r USING (player_id)
                    JOIN teams_tournaments tt USING (tournament_id, team_id)
                    WHERE p.user_id = :userId
                    UNION ALL
                    SELECT tt.tournament_id
                    FROM coaches c JOIN teams_coaches tc USING (coach_id)
                    JOIN teams_tournaments tt USING (team_id)
                    WHERE c.user_id = :userId
                    UNION ALL
                    SELECT m.tournament_id
                    FROM referees r JOIN matches m USING (referee_id)
                    WHERE r.user_id = :userId
               )
            """;

    /** Читает турниры пользователя с пагинацией и устойчивым порядком. */
    @Query(value = "SELECT t.* " + MY_TOURNAMENTS
            + "ORDER BY t.start_date DESC NULLS LAST, t.tournament_id DESC",
            countQuery = "SELECT COUNT(*) " + MY_TOURNAMENTS, nativeQuery = true)
    Page<TournamentEntity> findMine(@Param("userId") long userId, Pageable pageable);

    /**
     * Возвращает ID организатора, если у пользователя есть профиль организатора.
     */
    @Query(value = "SELECT organizer_id FROM organizers WHERE user_id = :userId",
            nativeQuery = true)
    Optional<Long> findOrganizerId(@Param("userId") long userId);

    /**
     * Удерживает турнир до записи заявки.
     */
    @Query(value =
            """
            SELECT tournament_id FROM tournaments
            WHERE tournament_id = :tournamentId FOR KEY SHARE
            """, nativeQuery = true)
    Optional<Long> lockTournamentKey(@Param(TOURNAMENT_ID_PARAM) long tournamentId);

    /**
     * Возвращает размер состава под блокировкой. Пустой результат означает, что команда не
     * участвует.
     */
    @Query(value =
            """
            SELECT t.players_per_team FROM teams_tournaments tt
            JOIN tournaments t USING (tournament_id)
            WHERE tt.tournament_id = :tournamentId AND tt.team_id = :team
            FOR KEY SHARE OF tt
            """, nativeQuery = true)
    Optional<Integer> playersPerTeam(
            @Param(TOURNAMENT_ID_PARAM) long tournamentId,
            @Param("team") long team
    );

    /**
     * Читает утверждённый состав команды.
     */
    @Query(value =
            """
            SELECT player_id FROM tournament_team_roster_players
            WHERE tournament_id = :tournamentId AND team_id = :team
            ORDER BY player_id
            """, nativeQuery = true)
    List<Long> confirmedPlayers(
            @Param(TOURNAMENT_ID_PARAM) long tournamentId,
            @Param("team") long team
    );

    /**
     * Копирует состав команды для турнира.
     */
    @Query(value =
            """
            WITH saved AS (
                INSERT INTO tournament_team_roster_players (tournament_id, team_id, player_id)
                SELECT :tournamentId, team_id, player_id FROM teams_players WHERE team_id = :team
                RETURNING player_id
            )
            SELECT player_id FROM saved ORDER BY player_id
            """, nativeQuery = true)
    List<Long> copyRoster(@Param(TOURNAMENT_ID_PARAM) long tournamentId, @Param("team") long team);

    /**
     * Блокирует турнир до завершения изменения состава.
     */
    @Query(value =
            """
            SELECT * FROM tournaments WHERE tournament_id = :tournamentId FOR UPDATE
            """, nativeQuery = true)
    Optional<TournamentEntity> lockForUpdate(@Param(TOURNAMENT_ID_PARAM) long tournamentId);

    /**
     * Проверяет состояние жеребьёвки.
     */
    @Query(value =
            """
            SELECT EXISTS (
                SELECT 1 FROM tournament_draws
                WHERE tournament_id = :tournamentId AND phase = 'CONFIRMED'
            )
            """, nativeQuery = true)
    boolean isDrawConfirmed(@Param(TOURNAMENT_ID_PARAM) long tournamentId);

    /**
     * Добавляет команду в турнир. Возвращает false только при отсутствии команды.
     */
    @Query(value =
            """
            WITH target_team AS (
                SELECT team_id FROM teams WHERE team_id = :teamId FOR KEY SHARE
            ),
            added AS (
                INSERT INTO teams_tournaments (tournament_id, team_id)
                SELECT :tournamentId, team_id FROM target_team
                ON CONFLICT (tournament_id, team_id) DO NOTHING
            )
            SELECT EXISTS (SELECT 1 FROM target_team)
            """, nativeQuery = true)
    boolean addParticipant(
            @Param(TOURNAMENT_ID_PARAM) long tournamentId,
            @Param("teamId") long teamId
    );

    /**
     * Удаляет связь команды с турниром и возвращает число удалённых связей.
     */
    @Modifying
    @Query(value =
            """
            DELETE FROM teams_tournaments
            WHERE tournament_id = :tournamentId AND team_id = :teamId
            """, nativeQuery = true)
    int removeParticipant(
            @Param(TOURNAMENT_ID_PARAM) long tournamentId,
            @Param("teamId") long teamId
    );

    /**
     * Возвращает актуальную версию состава участников.
     */
    @Query(value =
            """
            SELECT t.rosterRevision FROM TournamentEntity t WHERE t.id = :tournamentId
            """)
    long rosterRevision(@Param(TOURNAMENT_ID_PARAM) long tournamentId);
}
