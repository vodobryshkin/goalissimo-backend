package ru.goalissimo.backend.matches.infrastructure.config;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import ru.goalissimo.backend.matches.application.exception.MatchRefereeException;
import ru.goalissimo.backend.matches.infrastructure.adapter.in.MatchRefereeController;

/**
 * Преобразует отказ в назначении судьи в HTTP-ответ.
 */
@RestControllerAdvice(assignableTypes = MatchRefereeController.class)
public class MatchRefereeExceptionHandler {

    /**
     * Возвращает статус отказа и его код в поле detail.
     *
     * @param exception причина отказа в назначении
     * @return описание ошибки для клиента
     */
    @ExceptionHandler(MatchRefereeException.class)
    public ProblemDetail assignmentError(MatchRefereeException exception) {
        var status = switch (exception.getReason()) {
            case MATCH_NOT_FOUND, REFEREE_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case MATCH_REFEREE_FORBIDDEN -> HttpStatus.FORBIDDEN;
            case REFEREE_ROLE_REQUIRED -> HttpStatus.CONFLICT;
        };
        return ProblemDetail.forStatusAndDetail(status, exception.getMessage());
    }
}
