package ru.goalissimo.backend.tournaments.infrastructure.persistence.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.goalissimo.backend.tournaments.application.dto.TeamPlayer;
import ru.goalissimo.backend.tournaments.application.dto.TournamentTeam;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.entity.TeamEntity;

/**
 * Репозиторий команд и связей с тренерами.
 */
public interface TeamRepository extends JpaRepository<TeamEntity, Long> {

    /**
     * Имя параметра идентификатора команды.
     */
    String TEAM_PARAM = "team";

    /** Возвращает страницу команд с указанной частью названия без учёта регистра. */
    Page<TeamEntity> findByTitleContainingIgnoreCase(String title, Pageable pageable);

    /** Читает команды пользователя, объединяя обе его роли в одной строке команды. */
    @Query(value =
            """
            SELECT t.team_id AS id, t.title, t.logo_link,
                   BOOL_OR(m.is_player) AS player, BOOL_OR(m.is_coach) AS coach
            FROM (
                SELECT tp.team_id, true AS is_player, false AS is_coach
                FROM players p JOIN teams_players tp USING (player_id)
                WHERE p.user_id = :userId
                UNION ALL
                SELECT tc.team_id, false, true
                FROM coaches c JOIN teams_coaches tc USING (coach_id)
                WHERE c.user_id = :userId
            ) m JOIN teams t USING (team_id)
            GROUP BY t.team_id
            ORDER BY t.title, t.team_id
            """, nativeQuery = true)
    List<TeamMembershipRow> findMemberships(@Param("userId") long userId);

    /**
     * Возвращает ID тренера, если у пользователя есть профиль тренера.
     */
    @Query(value = "SELECT coach_id FROM coaches WHERE user_id = :userId", nativeQuery = true)
    Optional<Long> findCoachId(@Param("userId") long userId);

    /**
     * Подтверждает связь с тренером и удаляет совпадающую заявку одной операцией.
     */
    @Modifying
    @Query(value =
            """
            WITH confirmation AS (
                INSERT INTO teams_coaches (team_id, coach_id) VALUES (:teamId, :coachId)
                ON CONFLICT (coach_id, team_id) DO NOTHING
            )
            DELETE FROM coach_team_requests WHERE coach_id = :coachId AND team_id = :teamId
            """, nativeQuery = true)
    void confirmCoach(@Param("teamId") long teamId, @Param("coachId") long coachId);

    /**
     * Блокирует связь с командой и профиль тренера до записи заявки. Без связи результат пуст.
     */
    @Query(value =
            """
            SELECT tc.team_id FROM teams_coaches tc JOIN coaches c ON c.coach_id = tc.coach_id
            WHERE c.user_id = :userId AND tc.team_id = :teamId
            FOR SHARE OF c, tc
            """, nativeQuery = true)
    Optional<Long> lockCoachAssignment(
            @Param("userId") long userId,
            @Param("teamId") long teamId
    );

    /**
     * Удерживает состав команды до окончания транзакции.
     */
    @Query(value =
            """
            SELECT team_id, title, description, logo_link FROM teams
            WHERE team_id = :team FOR NO KEY UPDATE
            """, nativeQuery = true)
    Optional<TeamEntity> lockRoster(@Param(TEAM_PARAM) long team);

    /**
     * Проверяет подтверждённую связь тренера с командой.
     */
    @Query(value =
            """
            SELECT EXISTS (
                SELECT 1 FROM teams_coaches tc JOIN coaches c USING (coach_id)
                WHERE tc.team_id = :team AND c.user_id = :user
            )
            """, nativeQuery = true)
    boolean isConfirmedCoach(@Param(TEAM_PARAM) long team, @Param("user") long user);

    /**
     * Возвращает игроков по возрастанию ID. Параметр assigned выбирает игроков в составе или
     * вне его.
     */
    @Query(value =
            """
            SELECT p.player_id, COALESCE(u.full_name, u.username) AS display_name
            FROM players p JOIN users u ON u.user_id = p.user_id
            WHERE EXISTS (
                SELECT 1 FROM teams_players tp
                WHERE tp.team_id = :team AND tp.player_id = p.player_id
            ) = :assigned
            ORDER BY p.player_id
            """, nativeQuery = true)
    List<TeamPlayer> findPlayers(@Param(TEAM_PARAM) long team, @Param("assigned") boolean assigned);

    /**
     * Проверяет наличие профиля игрока.
     */
    @Query(value =
            """
            SELECT EXISTS (SELECT 1 FROM players WHERE player_id = :player)
            """, nativeQuery = true)
    boolean playerExists(@Param("player") long player);

    /**
     * Добавляет игрока в состав при отсутствии связи.
     */
    @Modifying
    @Query(value =
            """
            INSERT INTO teams_players (team_id, player_id) VALUES (:team, :player)
            ON CONFLICT (team_id, player_id) DO NOTHING
            """, nativeQuery = true)
    void addPlayer(@Param(TEAM_PARAM) long team, @Param("player") long player);

    /**
     * Удаляет игрока из состава команды.
     */
    @Modifying
    @Query(value =
            """
            DELETE FROM teams_players WHERE team_id = :team AND player_id = :player
            """, nativeQuery = true)
    void removePlayer(@Param(TEAM_PARAM) long team, @Param("player") long player);

    /**
     * Возвращает команды по возрастанию ID с признаком участия в турнире.
     */
    @Query(value =
            """
            SELECT t.team_id, t.title, tt.team_id IS NOT NULL AS participates
            FROM teams t LEFT JOIN teams_tournaments tt
                ON tt.team_id = t.team_id AND tt.tournament_id = :tournamentId
            ORDER BY t.team_id
            """, nativeQuery = true)
    List<TeamSelectionRow> findSelection(@Param("tournamentId") long tournamentId);

    /**
     * Возвращает команды турнира по возрастанию ID.
     */
    @Query(value =
            """
            SELECT t.team_id, t.title
            FROM teams_tournaments tt JOIN teams t ON t.team_id = tt.team_id
            WHERE tt.tournament_id = :tournamentId ORDER BY t.team_id
            """, nativeQuery = true)
    List<TournamentTeam> findParticipants(@Param("tournamentId") long tournamentId);

    /**
     * Блокирует команды по возрастанию ID.
     */
    @Query(value =
            """
            SELECT team_id FROM teams
            WHERE team_id IN (:ids) ORDER BY team_id FOR NO KEY UPDATE
            """, nativeQuery = true)
    List<Long> lockTeams(@Param("ids") List<Long> ids);
}
