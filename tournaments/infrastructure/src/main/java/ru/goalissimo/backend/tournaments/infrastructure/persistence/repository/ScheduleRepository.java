package ru.goalissimo.backend.tournaments.infrastructure.persistence.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.entity.ScheduleDraftEntity;

/**
 * Хранит черновики и опубликованное расписание турниров.
 */
public interface ScheduleRepository extends JpaRepository<ScheduleDraftEntity, Long> {

    /**
     * Имя параметра идентификатора турнира.
     */
    String TOURNAMENT_PARAM = "tournament";

    /**
     * Возвращает занятые интервалы команд и площадок других турниров.
     */
    @Query(value =
            """
            SELECT first_team_id, second_team_id, stadium_id, start_time, end_time
            FROM matches WHERE tournament_id <> :tournament
                AND (stadium_id IN (:stadiums)
                     OR first_team_id IN (:teams) OR second_team_id IN (:teams))
            """, nativeQuery = true)
    List<PlacementRow> findOccupied(
            @Param(TOURNAMENT_PARAM) long tournament,
            @Param("teams") List<Long> teams,
            @Param("stadiums") List<Long> stadiums
    );

    /**
     * Публикует матч или обновляет изменившееся размещение.
     */
    @Modifying
    @Query(value =
            """
            INSERT INTO matches (
                tournament_id, first_team_id, second_team_id, stadium_id, start_time, end_time
            ) VALUES (:tournament, :firstTeam, :secondTeam, :stadium, :start, :end)
            ON CONFLICT (tournament_id, first_team_id, second_team_id) DO UPDATE
            SET stadium_id = EXCLUDED.stadium_id, start_time = EXCLUDED.start_time,
                end_time = EXCLUDED.end_time
            WHERE (matches.stadium_id, matches.start_time, matches.end_time)
                IS DISTINCT FROM (EXCLUDED.stadium_id, EXCLUDED.start_time, EXCLUDED.end_time)
            """, nativeQuery = true)
    void upsertMatch(
            @Param(TOURNAMENT_PARAM) long tournament,
            @Param("firstTeam") long firstTeam,
            @Param("secondTeam") long secondTeam,
            @Param("stadium") long stadium,
            @Param("start") Instant start,
            @Param("end") Instant end
    );

    /**
     * Проверяет участие пользователя в командах турнира.
     */
    @Query(value =
            """
            SELECT EXISTS (
                SELECT FROM teams_tournaments tt WHERE tt.tournament_id = :tournament
                    AND (EXISTS (
                        SELECT FROM teams_coaches tc JOIN coaches c ON c.coach_id = tc.coach_id
                        WHERE tc.team_id = tt.team_id AND c.user_id = :user
                    ) OR EXISTS (
                        SELECT FROM teams_players tp JOIN players p ON p.player_id = tp.player_id
                        WHERE tp.team_id = tt.team_id AND p.user_id = :user
                    ))
            )
            """, nativeQuery = true)
    boolean isParticipant(@Param(TOURNAMENT_PARAM) long tournament, @Param("user") long user);

    /**
     * Возвращает опубликованные матчи по времени начала.
     */
    @Query(value =
            """
            SELECT m.match_id, m.first_team_id, m.second_team_id,
                   m.stadium_id, m.start_time, m.end_time, s.title, s.city, s.address, s.capacity,
                   a.title AS first_team_title, b.title AS second_team_title
            FROM matches m JOIN stadiums s ON s.stadium_id = m.stadium_id
            JOIN teams a ON a.team_id = m.first_team_id
            JOIN teams b ON b.team_id = m.second_team_id
            WHERE m.tournament_id = :tournament ORDER BY m.start_time, m.match_id
            """, nativeQuery = true)
    List<ScheduledMatchRow> findPublished(@Param(TOURNAMENT_PARAM) long tournament);

    /**
     * Возвращает матчи черновика по времени начала.
     */
    @Query(value =
            """
            SELECT m.match_id, m.first_team_id, m.second_team_id,
                   m.stadium_id, m.start_time, m.end_time, s.title, s.city, s.address, s.capacity,
                   a.title AS first_team_title, b.title AS second_team_title
            FROM tournament_schedule_draft_matches m JOIN stadiums s ON s.stadium_id = m.stadium_id
            JOIN teams a ON a.team_id = m.first_team_id
            JOIN teams b ON b.team_id = m.second_team_id
            WHERE m.draft_id = :draft ORDER BY m.start_time, m.match_id
            """, nativeQuery = true)
    List<ScheduledMatchRow> findDraftMatches(@Param("draft") long draft);

    /**
     * Возвращает черновик турнира.
     */
    Optional<ScheduleDraftEntity> findByTournamentId(long tournamentId);

    /**
     * Удаляет прежний черновик с его матчами.
     */
    @Modifying
    @Query("DELETE FROM ScheduleDraftEntity d WHERE d.tournamentId = :tournament")
    void deleteDraft(@Param(TOURNAMENT_PARAM) long tournament);
}
