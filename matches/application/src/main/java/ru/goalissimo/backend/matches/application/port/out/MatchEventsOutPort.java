package ru.goalissimo.backend.matches.application.port.out;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import ru.goalissimo.backend.matches.application.dto.MatchEventEditor;
import ru.goalissimo.backend.matches.domain.model.MatchEvent;
import ru.goalissimo.backend.matches.domain.model.MatchEventType;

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

    /** Выполняет запись и её проверки в одной транзакции. */
    <T> T inWriteTransaction(Supplier<T> operation);

    /** Блокирует опубликованный матч и возвращает актуальное время начала. */
    Optional<Instant> lockMatchStart(long matchId);

    /** Проверяет роль и связь пользователя с матчем. */
    boolean canEdit(long matchId, MatchEventEditor editor);

    /** Проверяет, что игрок входит в подтверждённый состав одной из команд матча. */
    boolean isRosterPlayer(long matchId, long playerId);

    /** Сохраняет новое событие и возвращает его с присвоенным ID. */
    MatchEvent create(long matchId, Long playerId, MatchEventType type, String description);

    /** Сохраняет правки в загруженном событии. */
    MatchEvent update(MatchEvent event);

    /** Удаляет событие по двум идентификаторам и возвращает количество удалённых строк. */
    long delete(long matchId, long eventId);
}
