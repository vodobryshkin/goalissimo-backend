package ru.goalissimo.backend.tournaments.infrastructure.persistence.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.entity.TournamentDrawEntity;

/**
 * Хранит состояние жеребьёвки турнира.
 */
public interface TournamentDrawRepository extends JpaRepository<TournamentDrawEntity, Long> {

    /**
     * Возвращает текущую жеребьёвку турнира.
     */
    Optional<TournamentDrawEntity> findByTournamentId(long tournamentId);

    /**
     * Заменяет жеребьёвку с присвоением нового идентификатора.
     */
    @Query(value =
            """
            INSERT INTO tournament_draws (tournament_id, roster_revision, phase, payload)
            VALUES (:tournament, :revision, :phase, CAST(:payload AS jsonb))
            ON CONFLICT (tournament_id) DO UPDATE
            SET draw_id = EXCLUDED.draw_id, roster_revision = EXCLUDED.roster_revision,
                phase = EXCLUDED.phase, payload = EXCLUDED.payload
            RETURNING draw_id
            """, nativeQuery = true)
    long replace(
            @Param("tournament") long tournament,
            @Param("revision") long revision,
            @Param("phase") String phase,
            @Param("payload") String payload
    );

    /**
     * Обновляет этап жеребьёвки и её снимок.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value =
            """
            UPDATE tournament_draws SET phase = :phase, payload = CAST(:payload AS jsonb)
            WHERE draw_id = :draw
            """, nativeQuery = true)
    void updateSnapshot(
            @Param("draw") long draw,
            @Param("phase") String phase,
            @Param("payload") String payload
    );
}
