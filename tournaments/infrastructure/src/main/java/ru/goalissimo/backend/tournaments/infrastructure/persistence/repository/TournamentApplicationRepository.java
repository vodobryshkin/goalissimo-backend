package ru.goalissimo.backend.tournaments.infrastructure.persistence.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.entity.TournamentApplicationEntity;

/**
 * Хранит заявки команд на участие в турнирах.
 */
public interface TournamentApplicationRepository
        extends JpaRepository<TournamentApplicationEntity, Long> {

    /**
     * Возвращает ID новой заявки. При повторной подаче результат пуст.
     */
    @Query(value =
            """
            INSERT INTO tournament_team_applications (tournament_id, team_id)
            VALUES (:tournamentId, :teamId)
            ON CONFLICT (tournament_id, team_id) DO NOTHING
            RETURNING application_id
            """, nativeQuery = true)
    Optional<Long> insertIfAbsent(
            @Param("tournamentId") long tournamentId,
            @Param("teamId") long teamId
    );

    /**
     * Возвращает идентификатор принятой заявки.
     */
    @Query(value =
            """
            SELECT a.id FROM TournamentApplicationEntity a
            WHERE a.tournamentId = :tournamentId AND a.teamId = :teamId
            """)
    long findApplicationId(
            @Param("tournamentId") long tournamentId,
            @Param("teamId") long teamId
    );
}
