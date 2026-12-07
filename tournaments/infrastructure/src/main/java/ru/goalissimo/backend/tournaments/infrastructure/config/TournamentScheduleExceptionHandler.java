package ru.goalissimo.backend.tournaments.infrastructure.config;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import ru.goalissimo.backend.tournaments.application.exception.OrganizerProfileNotFoundException;
import ru.goalissimo.backend.tournaments.application.exception.ScheduleAccessException;
import ru.goalissimo.backend.tournaments.application.exception.ScheduleDraftException;
import ru.goalissimo.backend.tournaments.application.exception.TournamentNotFoundException;
import ru.goalissimo.backend.tournaments.domain.exception.ScheduleRulesException;
import ru.goalissimo.backend.tournaments.domain.exception.TournamentOrganizerMismatchException;
import ru.goalissimo.backend.tournaments.infrastructure.adapter.in.TournamentScheduleController;
import ru.goalissimo.backend.tournaments.infrastructure.adapter.in.TournamentScheduleDraftController;

/**
 * Преобразует ошибки расписания турнира в HTTP-ответы.
 */
@RestControllerAdvice(assignableTypes = {
    TournamentScheduleController.class, TournamentScheduleDraftController.class
})
public class TournamentScheduleExceptionHandler {

    /**
     * Возвращает 400 при некорректных параметрах или формате тела.
     *
     * @return ответ с кодом ошибки запроса
     */
    @ExceptionHandler({
        HandlerMethodValidationException.class, MethodArgumentTypeMismatchException.class,
        MethodArgumentNotValidException.class, HttpMessageNotReadableException.class
    })
    public ProblemDetail invalidRequest() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "INVALID_SCHEDULE_REQUEST");
    }

    /**
     * Возвращает 403 при отсутствии права организатора на генерацию.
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
     * Возвращает 403 при запрете чтения или 409 до подтверждения жеребьёвки.
     *
     * @param failure причина отказа
     * @return ответ с кодом ошибки расписания
     */
    @ExceptionHandler(ScheduleAccessException.class)
    public ProblemDetail unavailableSchedule(ScheduleAccessException failure) {
        var status = failure.getReason() == ScheduleAccessException.Reason.SCHEDULE_DRAW_REQUIRED
                ? HttpStatus.CONFLICT : HttpStatus.FORBIDDEN;
        return ProblemDetail.forStatusAndDetail(status, failure.getMessage());
    }

    /**
     * Возвращает 400 при неверной длительности или 409 при отказе расчёта.
     *
     * @param failure причина отказа
     * @return ответ с кодом ошибки расчёта
     */
    @ExceptionHandler(ScheduleRulesException.class)
    public ProblemDetail unavailableSlot(ScheduleRulesException failure) {
        var status = failure.getReason() == ScheduleRulesException.Reason.INVALID_MATCH_DURATION
                ? HttpStatus.BAD_REQUEST : HttpStatus.CONFLICT;
        return ProblemDetail.forStatusAndDetail(status, failure.getMessage());
    }

    /**
     * Возвращает 404 при отсутствии данных или 409 при устаревшем черновике.
     *
     * @param failure причина отказа
     * @return ответ с кодом ошибки черновика
     */
    @ExceptionHandler(ScheduleDraftException.class)
    public ProblemDetail unavailableDraft(ScheduleDraftException failure) {
        var status = failure.getReason() == ScheduleDraftException.Reason.SCHEDULE_DRAFT_STALE
                ? HttpStatus.CONFLICT : HttpStatus.NOT_FOUND;
        return ProblemDetail.forStatusAndDetail(status, failure.getMessage());
    }
}
