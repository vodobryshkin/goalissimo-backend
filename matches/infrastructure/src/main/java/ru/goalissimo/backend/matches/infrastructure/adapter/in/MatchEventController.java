package ru.goalissimo.backend.matches.infrastructure.adapter.in;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import ru.goalissimo.backend.matches.application.exception.MatchEventEditException;
import ru.goalissimo.backend.matches.application.port.in.MatchEventsInPort;
import ru.goalissimo.backend.matches.domain.model.MatchEvent;
import ru.goalissimo.backend.matches.infrastructure.dto.web.MatchEventRequest;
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
     * Возвращает список событий матча.
     *
     * @apiNote Возвращает все сохранённые события опубликованного матча в порядке возрастания
     *     идентификатора. Для матча без событий возвращается пустой массив. Для доступа нужен
     *     действительный JWT. Подходит любая роль.
     *
     * @param matchId положительный идентификатор опубликованного матча из расписания
     * @return 200 с массивом событий, в том числе пустым, 400 если matchId не является
     *     положительным целым числом формата int64, 401 без действительного JWT,
     *     404 если матч отсутствует
     */
    @GetMapping(value = EVENTS_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
    public List<MatchEventResponse> list(@PathVariable(MATCH_ID) @Positive long matchId) {
        return events.list(matchId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "MATCH_NOT_FOUND"))
                .stream().map(MatchEventController::response).toList();
    }

    /**
     * Возвращает одно событие матча.
     *
     * @apiNote Возвращает событие, зарегистрированное в указанном опубликованном матче.
     *     Для доступа нужен действительный JWT. Подходит любая роль.
     *
     * @param matchId положительный идентификатор опубликованного матча из расписания
     * @param eventId положительный идентификатор события из списка событий
     * @return 200 с событием, 400 если любой из идентификаторов не является положительным
     *     целым числом формата int64, 401 без действительного JWT, 404 если матч или событие
     *     отсутствует либо событие принадлежит другому матчу
     */
    @GetMapping(value = EVENT_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
    public MatchEventResponse get(
            @PathVariable(MATCH_ID) @Positive long matchId,
            @PathVariable(EVENT_ID) @Positive long eventId
    ) {
        return events.get(matchId, eventId).map(MatchEventController::response)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "MATCH_EVENT_NOT_FOUND"));
    }

    /**
     * Добавляет событие после начала матча.
     *
     * @apiNote Для GOAL обязателен playerId игрока из подтверждённого состава матча.
     *
     * @param matchId идентификатор матча
     * @param request тип, описание и идентификатор игрока
     * @param jwt проверенный токен пользователя
     * @return 201 с созданным событием, 400 при некорректном запросе, в том числе
     *     GOAL_PLAYER_REQUIRED при отсутствии игрока у гола и PLAYER_NOT_IN_MATCH_ROSTER
     *     для игрока вне состава, 401 без JWT, 403 без права редактирования,
     *     404 если матч отсутствует, 409 если матч ещё не начался
     * @ignoreParams jwt
     */
    @PostMapping(value = EVENTS_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public MatchEventResponse create(
            @PathVariable(MATCH_ID) @Positive long matchId,
            @Valid @RequestBody MatchEventRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return response(events.create(matchId, JwtMatchEditor.from(jwt), request.changes()));
    }

    /**
     * Исправляет переданные поля события после начала матча.
     *
     * @apiNote Пропущенные поля сохраняются. Если итоговый тип события GOAL, у него должен
     *     быть игрок из подтверждённого состава матча. При другом итоговом типе значение null
     *     для playerId снимает привязку к игроку. При отказе событие сохраняется без изменений.
     *
     * @param matchId идентификатор матча
     * @param eventId идентификатор события
     * @param request изменяемые поля события
     * @param jwt проверенный токен пользователя
     * @return 200 с изменённым событием, 400 при некорректном запросе, в том числе
     *     GOAL_PLAYER_REQUIRED при отсутствии игрока у гола и PLAYER_NOT_IN_MATCH_ROSTER
     *     для игрока вне состава, 401 без JWT, 403 без права редактирования,
     *     404 если матч или событие отсутствует, 409 если матч ещё не начался
     * @ignoreParams jwt
     */
    @PatchMapping(value = EVENT_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
    public MatchEventResponse update(
            @PathVariable(MATCH_ID) @Positive long matchId,
            @PathVariable(EVENT_ID) @Positive long eventId,
            @Valid @RequestBody MatchEventRequest request, @AuthenticationPrincipal Jwt jwt
    ) {
        return response(events.update(
                matchId, eventId, JwtMatchEditor.from(jwt), request.changes()));
    }

    /**
     * Удаляет событие после начала матча.
     *
     * @param matchId идентификатор матча
     * @param eventId идентификатор события
     * @param jwt проверенный токен пользователя
     * @ignoreParams jwt
     */
    @DeleteMapping(EVENT_PATH)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @PathVariable(MATCH_ID) @Positive long matchId,
            @PathVariable(EVENT_ID) @Positive long eventId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        events.delete(matchId, eventId, JwtMatchEditor.from(jwt));
    }

    /** Преобразует ошибки записи в HTTP-ответы. */
    @ExceptionHandler(MatchEventEditException.class)
    public ProblemDetail editError(MatchEventEditException exception) {
        var status = switch (exception.getReason()) {
            case MATCH_NOT_FOUND, MATCH_EVENT_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case MATCH_EVENT_FORBIDDEN -> HttpStatus.FORBIDDEN;
            case MATCH_NOT_STARTED -> HttpStatus.CONFLICT;
            case INVALID_MATCH_EVENT, GOAL_PLAYER_REQUIRED, PLAYER_NOT_IN_MATCH_ROSTER ->
                    HttpStatus.BAD_REQUEST;
        };
        return ProblemDetail.forStatusAndDetail(status, exception.getMessage());
    }

    private static MatchEventResponse response(MatchEvent event) {
        return new MatchEventResponse(
                event.id(), event.playerId(), event.type(), event.description());
    }
}
