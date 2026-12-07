package ru.goalissimo.backend.tournaments.infrastructure.config;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import ru.goalissimo.backend.tournaments.application.exception.DrawStateException;
import ru.goalissimo.backend.tournaments.application.exception.OrganizerProfileNotFoundException;
import ru.goalissimo.backend.tournaments.application.exception.TournamentNotFoundException;
import ru.goalissimo.backend.tournaments.domain.exception.DrawRulesException;
import ru.goalissimo.backend.tournaments.domain.exception.TournamentOrganizerMismatchException;
import ru.goalissimo.backend.tournaments.infrastructure.adapter.in.TournamentDrawController;

/**
 * Преобразует ошибки жеребьёвки в HTTP-ответы.
 */
@RestControllerAdvice(assignableTypes = TournamentDrawController.class)
public class TournamentDrawExceptionHandler {

    /**
     * Возвращает 400 при некорректных параметрах.
     *
     * @return ответ с кодом ошибки запроса
     */
    @ExceptionHandler({
        HandlerMethodValidationException.class, MethodArgumentTypeMismatchException.class,
        MethodArgumentNotValidException.class, HttpMessageNotReadableException.class
    })
    public ProblemDetail invalidRequest() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "INVALID_DRAW_REQUEST");
    }

    /**
     * Возвращает 403 при отсутствии права организатора на турнир.
     *
     * @param failure причина отказа
     * @return ответ с кодом ошибки доступа
     */
    @ExceptionHandler({
        OrganizerProfileNotFoundException.class, TournamentOrganizerMismatchException.class
    })
    public ProblemDetail forbidden(RuntimeException failure) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, failure.getMessage());
    }

    /**
     * Возвращает 404 при отсутствии турнира.
     *
     * @param failure ошибка поиска турнира
     * @return ответ с кодом ошибки поиска
     */
    @ExceptionHandler(TournamentNotFoundException.class)
    public ProblemDetail missingTournament(TournamentNotFoundException failure) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, failure.getMessage());
    }

    /**
     * Возвращает 404 при отсутствии жеребьёвки или 409 при недопустимом переходе.
     *
     * @param failure причина отказа
     * @return ответ с кодом состояния жеребьёвки
     */
    @ExceptionHandler(DrawStateException.class)
    public ProblemDetail invalidState(DrawStateException failure) {
        var status = failure.getReason() == DrawStateException.Reason.DRAW_NOT_FOUND
                ? HttpStatus.NOT_FOUND : HttpStatus.CONFLICT;
        return ProblemDetail.forStatusAndDetail(status, failure.getMessage());
    }

    /**
     * Возвращает 400 при ошибке рейтингов или формата корзин и 409 при нехватке команд.
     *
     * @param failure нарушенное правило жеребьёвки
     * @return ответ с кодом причины отказа
     */
    @ExceptionHandler(DrawRulesException.class)
    public ProblemDetail invalidRules(DrawRulesException failure) {
        var status = failure.getReason() == DrawRulesException.Reason.DRAW_INSUFFICIENT_TEAMS
                ? HttpStatus.CONFLICT : HttpStatus.BAD_REQUEST;
        return ProblemDetail.forStatusAndDetail(status, failure.getMessage());
    }
}
