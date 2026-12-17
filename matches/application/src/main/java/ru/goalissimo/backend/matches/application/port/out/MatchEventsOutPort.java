package ru.goalissimo.backend.matches.application.port.out;

import java.util.List;
import java.util.Optional;
import ru.goalissimo.backend.matches.domain.model.MatchEvent;

/**
 * Хранилище событий опубликованного матча.
 */
public interface MatchEventsOutPort {

    /**
     * Проверяет наличие опубликованного матча.
     *
     * @param matchId идентификатор матча
     * @return true, если матч опубликован
     */
    boolean matchExists(long matchId);

    /**
     * Читает зарегистрированные события матча.
     *
     * @param matchId идентификатор матча
     * @return события в порядке возрастания идентификатора
     */
    List<MatchEvent> findAll(long matchId);

    /**
     * Ищет событие по идентификатору в рамках одного матча.
     *
     * @param matchId идентификатор матча
     * @param eventId идентификатор события
     * @return найденное событие или пустой Optional
     */
    Optional<MatchEvent> findById(long matchId, long eventId);
}
