package ru.goalissimo.backend.tournaments.infrastructure.persistence.repository;

import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.goalissimo.backend.tournaments.infrastructure.persistence.entity.DraftMatchEntity;

/**
 * Сохраняет матчи черновика расписания.
 */
public interface DraftMatchRepository extends JpaRepository<DraftMatchEntity, Long> {

    /**
     * Меняет площадку и время матча в черновике.
     */
    @Modifying
    @Query(value =
            """
            UPDATE DraftMatchEntity m SET m.stadiumId = :stadium, m.start = :start, m.end = :end
            WHERE m.draftId = :draft AND m.id = :match
            """)
    void move(
            @Param("draft") long draft,
            @Param("match") long match,
            @Param("stadium") long stadium,
            @Param("start") Instant start,
            @Param("end") Instant end
    );
}
