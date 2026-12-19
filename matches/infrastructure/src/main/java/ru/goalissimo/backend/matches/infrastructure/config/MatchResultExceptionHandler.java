package ru.goalissimo.backend.matches.infrastructure.config;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import ru.goalissimo.backend.matches.application.exception.MatchResultException;
import ru.goalissimo.backend.matches.infrastructure.adapter.in.MatchResultController;

/**
 * Преобразует ошибки подтверждения результата матча в HTTP-ответы.
 */
@RestControllerAdvice(assignableTypes = MatchResultController.class)
public class MatchResultExceptionHandler {

    /**
     * Возвращает HTTP-статус и код ошибки в поле detail.
     *
     * @param exception причина отказа в подтверждении результата
     * @return описание ошибки для клиента
     */
    @ExceptionHandler(MatchResultException.class)
    public ProblemDetail resultError(MatchResultException exception) {
        var status = switch (exception.getReason()) {
            case MATCH_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case MATCH_RESULT_FORBIDDEN -> HttpStatus.FORBIDDEN;
            case INVALID_MATCH_SCORE, MATCH_SCORE_OUTCOME_MISMATCH -> HttpStatus.BAD_REQUEST;
            case MATCH_NOT_ENDED, MATCH_GOAL_TEAM_UNRESOLVED, MATCH_RESULT_SCORE_MISMATCH ->
                    HttpStatus.CONFLICT;
        };
        return ProblemDetail.forStatusAndDetail(status, exception.getMessage());
    }
}
