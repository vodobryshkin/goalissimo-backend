package ru.goalissimo.backend.matches.infrastructure.persistence.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.goalissimo.backend.matches.infrastructure.persistence.entity.MatchEventEntity;

/**
 * Репозиторий событий опубликованных матчей.
 */
public interface MatchEventRepository extends JpaRepository<MatchEventEntity, Long> {

    /**
     * Читает события матча вместе со связанными игроками.
     *
     * @param matchId идентификатор матча
     * @return события по возрастанию идентификатора
     */
    @EntityGraph(attributePaths = "player")
    List<MatchEventEntity> findAllByMatchIdOrderByIdAsc(long matchId);

    /**
     * Читает событие и его игрока по идентификаторам матча и события.
     *
     * @param matchId идентификатор матча
     * @param eventId идентификатор события
     * @return найденное событие или пустой Optional
     */
    @EntityGraph(attributePaths = "player")
    Optional<MatchEventEntity> findByMatchIdAndId(long matchId, long eventId);
}
