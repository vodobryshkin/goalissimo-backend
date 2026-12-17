package ru.goalissimo.backend.matches.infrastructure.adapter.out;

import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import ru.goalissimo.backend.matches.application.port.out.MatchEventsOutPort;
import ru.goalissimo.backend.matches.domain.model.MatchEvent;
import ru.goalissimo.backend.matches.infrastructure.persistence.entity.MatchEventEntity;
import ru.goalissimo.backend.matches.infrastructure.persistence.repository.MatchEventRepository;
import ru.goalissimo.backend.matches.infrastructure.persistence.repository.MatchRepository;

/**
 * Загружает события матчей через Spring Data JPA.
 */
@Repository
public class JpaMatchEventsAdapter implements MatchEventsOutPort {

    private final MatchRepository matches;
    private final MatchEventRepository events;

    /**
     * Создаёт адаптер чтения событий.
     *
     * @param matches репозиторий опубликованных матчей
     * @param events репозиторий событий
     */
    public JpaMatchEventsAdapter(MatchRepository matches, MatchEventRepository events) {
        this.matches = matches;
        this.events = events;
    }

    /** {@inheritDoc} */
    @Override
    public boolean matchExists(long matchId) {
        return matches.existsById(matchId);
    }

    /** {@inheritDoc} */
    @Override
    public List<MatchEvent> findAll(long matchId) {
        return events.findAllByMatchIdOrderByIdAsc(matchId).stream()
                .map(entity -> event(matchId, entity)).toList();
    }

    /** {@inheritDoc} */
    @Override
    public Optional<MatchEvent> findById(long matchId, long eventId) {
        return events.findByMatchIdAndId(matchId, eventId).map(entity -> event(matchId, entity));
    }

    private static MatchEvent event(long matchId, MatchEventEntity entity) {
        var player = entity.getPlayer();
        Long playerId = player == null ? null : player.getId();
        return new MatchEvent(
                entity.getId(), matchId, playerId, entity.getType(), entity.getDescription());
    }
}
