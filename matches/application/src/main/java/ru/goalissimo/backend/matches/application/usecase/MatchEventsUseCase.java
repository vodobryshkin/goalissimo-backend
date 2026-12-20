package ru.goalissimo.backend.matches.application.usecase;

import java.time.Clock;
import java.util.List;
import java.util.Optional;
import ru.goalissimo.backend.matches.application.dto.MatchEditor;
import ru.goalissimo.backend.matches.application.dto.MatchEventChanges;
import ru.goalissimo.backend.matches.application.exception.MatchEventEditException;
import ru.goalissimo.backend.matches.application.exception.MatchEventEditException.Reason;
import ru.goalissimo.backend.matches.application.port.in.MatchEventsInPort;
import ru.goalissimo.backend.matches.application.port.out.MatchEventsOutPort;
import ru.goalissimo.backend.matches.domain.model.MatchEvent;
import ru.goalissimo.backend.matches.domain.model.MatchEventType;

/**
 * Сценарии просмотра и записи событий опубликованного матча.
 */
public final class MatchEventsUseCase implements MatchEventsInPort {

    private final MatchEventsOutPort events;
    private final Clock clock;

    /**
     * Создаёт сценарии чтения событий.
     *
     * @param events хранилище событий матчей
     * @param clock источник текущего времени
     */
    public MatchEventsUseCase(MatchEventsOutPort events, Clock clock) {
        this.events = events;
        this.clock = clock;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<List<MatchEvent>> list(long matchId) {
        var matchEvents = events.findAll(matchId);
        if (matchEvents.isEmpty() && !events.matchExists(matchId)) {
            return Optional.empty();
        }
        return Optional.of(matchEvents);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<MatchEvent> get(long matchId, long eventId) {
        return events.findById(matchId, eventId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public MatchEvent create(long matchId, MatchEditor editor, MatchEventChanges changes) {
        return events.inWriteTransaction(() -> {
            checkEditing(matchId, editor);
            if (changes.getType() == null || changes.getDescription() == null) {
                throw new MatchEventEditException(Reason.INVALID_MATCH_EVENT);
            }
            validateFields(
                    matchId, changes.getType(), changes.getPlayerId(), changes.getDescription(),
                    true);
            return events.create(
                    matchId, changes.getPlayerId(), changes.getType(), changes.getDescription());
        });
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public MatchEvent update(
            long matchId, long eventId, MatchEditor editor, MatchEventChanges changes
    ) {
        return events.inWriteTransaction(() -> {
            checkEditing(matchId, editor);
            var event = events.findById(matchId, eventId)
                    .orElseThrow(() -> new MatchEventEditException(Reason.MATCH_EVENT_NOT_FOUND));
            if (!changes.isPlayerSpecified() && changes.getType() == null
                    && changes.getDescription() == null) {
                throw new MatchEventEditException(Reason.INVALID_MATCH_EVENT);
            }
            Long playerId = changes.isPlayerSpecified()
                    ? changes.getPlayerId() : event.getPlayerId();
            var type = changes.getType() == null ? event.getType() : changes.getType();
            String description = changes.getDescription() == null
                    ? event.getDescription() : changes.getDescription();
            validateFields(matchId, type, playerId, description, changes.isPlayerSpecified());
            return events.update(new MatchEvent(eventId, matchId, playerId, type, description));
        });
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void delete(long matchId, long eventId, MatchEditor editor) {
        events.inWriteTransaction(() -> {
            checkEditing(matchId, editor);
            if (events.delete(matchId, eventId) == 0) {
                throw new MatchEventEditException(Reason.MATCH_EVENT_NOT_FOUND);
            }
            return null;
        });
    }

    private void checkEditing(long matchId, MatchEditor editor) {
        if (!editor.isOrganizer() && !editor.isReferee()) {
            throw new MatchEventEditException(Reason.MATCH_EVENT_FORBIDDEN);
        }
        var start = events.lockMatchStart(matchId)
                .orElseThrow(() -> new MatchEventEditException(Reason.MATCH_NOT_FOUND));
        if (!events.canEdit(matchId, editor)) {
            throw new MatchEventEditException(Reason.MATCH_EVENT_FORBIDDEN);
        }
        if (clock.instant().isBefore(start)) {
            throw new MatchEventEditException(Reason.MATCH_NOT_STARTED);
        }
    }

    private void validateFields(
            long matchId, MatchEventType type, Long playerId, String description,
            boolean playerSpecified
    ) {
        if (description.isBlank()) {
            throw new MatchEventEditException(Reason.INVALID_MATCH_EVENT);
        }
        boolean goal = type == MatchEventType.GOAL;
        if (goal && playerId == null) {
            throw new MatchEventEditException(Reason.GOAL_PLAYER_REQUIRED);
        }
        // Для гола проверяется и ранее сохранённый игрок.
        boolean checkRoster = goal || playerSpecified;
        if (checkRoster && playerId != null && !events.isRosterPlayer(matchId, playerId)) {
            throw new MatchEventEditException(Reason.PLAYER_NOT_IN_MATCH_ROSTER);
        }
    }
}
