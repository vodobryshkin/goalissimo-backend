package ru.goalissimo.backend.matches.infrastructure.adapter.in;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import ru.goalissimo.backend.matches.application.port.in.MatchEventsInPort;
import ru.goalissimo.backend.matches.domain.model.MatchEvent;
import ru.goalissimo.backend.matches.infrastructure.dto.web.MatchEventResponse;

/**
 * События матчей.
 */
@RestController
public class MatchEventController {

    /**
     * Путь к списку событий матча.
     */
    public static final String EVENTS_PATH = "/api/v1/matches/{matchId}/events";

    /**
     * Путь к одному событию матча.
     */
    public static final String EVENT_PATH = "/api/v1/matches/{matchId}/events/{eventId}";

    private static final String MATCH_ID = "matchId";
    private static final String EVENT_ID = "eventId";

    private final MatchEventsInPort events;

    /**
     * Создаёт контроллер событий матчей.
     *
     * @param events сценарии просмотра событий
     */
    public MatchEventController(MatchEventsInPort events) {
        this.events = events;
    }

    /**
     * Список событий матча.
     *
     * @apiNote Возвращает все сохранённые события опубликованного матча в порядке возрастания
     *     идентификатора. Для матча без событий возвращается пустой массив. Для доступа нужен
     *     действительный JWT. Подходит любая роль.
     *
     * @param matchId идентификатор опубликованного матча из расписания
     * @return 200 с массивом событий, 400 если matchId не является целым числом формата int64,
     *     401 без действительного JWT, 404 если матч отсутствует
     */
    @GetMapping(value = EVENTS_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
    public List<MatchEventResponse> list(@PathVariable(MATCH_ID) long matchId) {
        return events.list(matchId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "MATCH_NOT_FOUND"))
                .stream().map(MatchEventController::response).toList();
    }

    /**
     * Одно событие матча.
     *
     * @apiNote Возвращает событие, зарегистрированное в указанном опубликованном матче.
     *     Для доступа нужен действительный JWT. Подходит любая роль.
     *
     * @param matchId идентификатор опубликованного матча из расписания
     * @param eventId идентификатор события из списка событий
     * @return 200 с событием, 400 при некорректном идентификаторе, 401 без действительного JWT,
     *     404 если в указанном матче нет такого события
     */
    @GetMapping(value = EVENT_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
    public MatchEventResponse get(
            @PathVariable(MATCH_ID) long matchId, @PathVariable(EVENT_ID) long eventId
    ) {
        return events.get(matchId, eventId).map(MatchEventController::response)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "MATCH_EVENT_NOT_FOUND"));
    }

    private static MatchEventResponse response(MatchEvent event) {
        return new MatchEventResponse(
                event.id(), event.playerId(), event.type(), event.description());
    }
}
