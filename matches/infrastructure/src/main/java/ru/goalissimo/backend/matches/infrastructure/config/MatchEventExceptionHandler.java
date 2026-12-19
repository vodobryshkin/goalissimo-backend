package ru.goalissimo.backend.matches.infrastructure.config;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import ru.goalissimo.backend.matches.application.exception.MatchEventEditException;
import ru.goalissimo.backend.matches.infrastructure.adapter.in.MatchEventController;

/**
 * Преобразует ошибки записи событий матча в HTTP-ответы.
 */
@RestControllerAdvice(assignableTypes = MatchEventController.class)
public class MatchEventExceptionHandler {

    /**
     * Возвращает HTTP-статус и код ошибки в поле detail.
     *
     * @param exception причина отказа в записи события
     * @return описание ошибки для клиента
     */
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
}
