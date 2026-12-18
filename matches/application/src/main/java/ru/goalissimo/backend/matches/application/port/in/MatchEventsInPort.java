package ru.goalissimo.backend.matches.application.port.in;

import java.util.List;
import java.util.Optional;
import ru.goalissimo.backend.matches.application.dto.MatchEventChanges;
import ru.goalissimo.backend.matches.application.dto.MatchEventEditor;
import ru.goalissimo.backend.matches.domain.model.MatchEvent;

/**
 * Просмотр и запись событий опубликованного матча.
 */
public interface MatchEventsInPort {

    /**
     * Возвращает события матча в порядке возрастания идентификатора.
     *
     * @param matchId идентификатор матча
     * @return список, в том числе пустой, или пустой Optional при отсутствии матча
     */
    Optional<List<MatchEvent>> list(long matchId);

    /**
     * Возвращает событие указанного матча.
     *
     * @param matchId идентификатор матча
     * @param eventId идентификатор события
     * @return событие или пустой Optional, если в этом матче такого события нет
     */
    Optional<MatchEvent> get(long matchId, long eventId);

    /** Добавляет событие в начавшийся матч. */
    MatchEvent create(long matchId, MatchEventEditor editor, MatchEventChanges changes);

    /** Применяет переданные изменения к событию указанного матча. */
    MatchEvent update(
            long matchId, long eventId, MatchEventEditor editor, MatchEventChanges changes
    );

    /** Удаляет событие указанного матча. */
    void delete(long matchId, long eventId, MatchEventEditor editor);
}
