package ru.goalissimo.backend.matches.infrastructure.adapter.out;

import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import ru.goalissimo.backend.matches.application.dto.MatchEditor;
import ru.goalissimo.backend.matches.application.port.out.MatchEventsOutPort;
import ru.goalissimo.backend.matches.domain.model.MatchEvent;
import ru.goalissimo.backend.matches.domain.model.MatchEventType;
import ru.goalissimo.backend.matches.infrastructure.persistence.entity.MatchEntity;
import ru.goalissimo.backend.matches.infrastructure.persistence.entity.MatchEventEntity;
import ru.goalissimo.backend.matches.infrastructure.persistence.repository.MatchEventRepository;
import ru.goalissimo.backend.matches.infrastructure.persistence.repository.MatchRepository;
import ru.goalissimo.backend.users.infrastructure.persistence.entity.PlayerEntity;

/**
 * Загружает события матчей через Spring Data JPA.
 */
@Repository
public class JpaMatchEventsAdapter implements MatchEventsOutPort {

    private final MatchRepository matches;
    private final MatchEventRepository events;
    private final EntityManager entityManager;

    /**
     * Создаёт адаптер чтения событий.
     *
     * @param matches репозиторий опубликованных матчей
     * @param events репозиторий событий
     * @param entityManager контекст данных профиля игрока
     */
    public JpaMatchEventsAdapter(
            MatchRepository matches, MatchEventRepository events, EntityManager entityManager
    ) {
        this.matches = matches;
        this.events = events;
        this.entityManager = entityManager;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public boolean matchExists(long matchId) {
        return matches.existsById(matchId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public List<MatchEvent> findAll(long matchId) {
        return events.findAllByMatchIdOrderByIdAsc(matchId).stream()
                .map(entity -> event(matchId, entity)).toList();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public Optional<MatchEvent> findById(long matchId, long eventId) {
        return events.findByMatchIdAndId(matchId, eventId).map(entity -> event(matchId, entity));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public <T> T inWriteTransaction(Supplier<T> operation) {
        return operation.get();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<Instant> lockMatchStart(long matchId) {
        return matches.findForUpdate(matchId).map(MatchEntity::getStart);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean canEdit(long matchId, MatchEditor editor) {
        return matches.canEdit(
                matchId, editor.getUserId(), editor.isOrganizer(), editor.isReferee());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isRosterPlayer(long matchId, long playerId) {
        return events.isRosterPlayer(matchId, playerId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public MatchEvent create(long matchId, Long playerId, MatchEventType type, String description) {
        var entity = MatchEventEntity.create(
                matches.getReferenceById(matchId), player(playerId), type, description);
        return event(matchId, events.save(entity));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public MatchEvent update(MatchEvent event) {
        var entity = events.getReferenceById(event.getId());
        entity.update(player(event.getPlayerId()), event.getType(), event.getDescription());
        return event;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public long delete(long matchId, long eventId) {
        return events.deleteByMatchIdAndId(matchId, eventId);
    }

    private PlayerEntity player(Long playerId) {
        return playerId == null ? null : entityManager.getReference(PlayerEntity.class, playerId);
    }

    private static MatchEvent event(long matchId, MatchEventEntity entity) {
        var player = entity.getPlayer();
        Long playerId = player == null ? null : player.getId();
        return new MatchEvent(
                entity.getId(), matchId, playerId, entity.getType(), entity.getDescription());
    }
}
