package ru.goalissimo.backend.tournaments.infrastructure.persistence.repository;

import java.util.Optional;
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
}
