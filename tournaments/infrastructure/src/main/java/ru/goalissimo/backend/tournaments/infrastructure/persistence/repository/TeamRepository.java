package ru.goalissimo.backend.tournaments.infrastructure.persistence.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.goalissimo.backend.tournaments.application.dto.TournamentTeam;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.entity.TeamEntity;

/**
 * Репозиторий команд и связей с тренерами.
 */
public interface TeamRepository extends JpaRepository<TeamEntity, Long> {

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
}
