package ru.goalissimo.backend.matches.infrastructure.persistence.repository;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.goalissimo.backend.matches.infrastructure.persistence.entity.MatchEntity;

/**
 * Репозиторий опубликованных матчей.
 */
public interface MatchRepository extends JpaRepository<MatchEntity, Long> {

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
              AND (:titlePattern = '' OR tournament.title ILIKE :titlePattern ESCAPE '\\'
                   OR firstTeam.title ILIKE :titlePattern ESCAPE '\\'
                   OR secondTeam.title ILIKE :titlePattern ESCAPE '\\')
            ORDER BY m.start, m.id
            """, countQuery =
            """
            SELECT COUNT(m)
            FROM MatchEntity m
            JOIN m.tournament tournament
            JOIN m.firstTeam firstTeam
            JOIN m.secondTeam secondTeam
            WHERE m.start >= :earliestStart
              AND (:titlePattern = '' OR tournament.title ILIKE :titlePattern ESCAPE '\\'
                   OR firstTeam.title ILIKE :titlePattern ESCAPE '\\'
                   OR secondTeam.title ILIKE :titlePattern ESCAPE '\\')
            """)
    Page<MatchEntity> findStartingFrom(
            @Param("earliestStart") Instant from, @Param("titlePattern") String titlePattern,
            Pageable pageable
    );

    /** Блокирует строку матча на время записи событий. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM MatchEntity m WHERE m.id = :matchId")
    Optional<MatchEntity> findForUpdate(@Param("matchId") long matchId);
}
