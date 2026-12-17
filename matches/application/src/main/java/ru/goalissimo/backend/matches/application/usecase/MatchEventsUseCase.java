package ru.goalissimo.backend.matches.application.usecase;

import java.util.List;
import java.util.Optional;
import ru.goalissimo.backend.matches.application.port.in.MatchEventsInPort;
import ru.goalissimo.backend.matches.application.port.out.MatchEventsOutPort;
import ru.goalissimo.backend.matches.domain.model.MatchEvent;

/**
 * Сценарии просмотра событий опубликованного матча.
 */
public final class MatchEventsUseCase implements MatchEventsInPort {

    private final MatchEventsOutPort events;

    /**
     * Создаёт сценарии чтения событий.
     *
     * @param events хранилище событий матчей
     */
    public MatchEventsUseCase(MatchEventsOutPort events) {
        this.events = events;
    }

    /** {@inheritDoc} */
    @Override
    public Optional<List<MatchEvent>> list(long matchId) {
        var matchEvents = events.findAll(matchId);
        if (matchEvents.isEmpty() && !events.matchExists(matchId)) {
            return Optional.empty();
        }
        return Optional.of(matchEvents);
    }

    /** {@inheritDoc} */
    @Override
    public Optional<MatchEvent> get(long matchId, long eventId) {
        return events.findById(matchId, eventId);
    }
}
