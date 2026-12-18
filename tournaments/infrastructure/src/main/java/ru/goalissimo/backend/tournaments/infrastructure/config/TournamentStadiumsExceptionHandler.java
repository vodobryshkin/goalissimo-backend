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
import ru.goalissimo.backend.tournaments.application.exception.PublishedMatchWindowException;
import ru.goalissimo.backend.tournaments.application.exception.StadiumAccessException;
import ru.goalissimo.backend.tournaments.application.exception.TournamentNotFoundException;
import ru.goalissimo.backend.tournaments.domain.exception.InvalidStadiumException;
import ru.goalissimo.backend.tournaments.domain.exception.TournamentOrganizerMismatchException;
import ru.goalissimo.backend.tournaments.infrastructure.adapter.in.TournamentStadiumsController;

/**
 * Преобразует ошибки запросов к стадионам турнира в HTTP-ответы.
 */
@RestControllerAdvice(assignableTypes = TournamentStadiumsController.class)
public class TournamentStadiumsExceptionHandler {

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
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "INVALID_STADIUM_REQUEST");
    }

    /**
     * Возвращает 400 при нарушении правил площадки или окна.
     *
     * @param failure нарушенное правило
     * @return ответ с кодом ошибки данных
     */
    @ExceptionHandler(InvalidStadiumException.class)
    public ProblemDetail invalidStadium(InvalidStadiumException failure) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, failure.getMessage());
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
     * Возвращает 409 с идентификатором матча, который потерял бы доступное время.
     *
     * @param failure конфликт опубликованного расписания
     * @return описание конфликта с полем matchId
     */
    @ExceptionHandler(PublishedMatchWindowException.class)
    public ProblemDetail publishedMatch(PublishedMatchWindowException failure) {
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, failure.getMessage());
        problem.setProperty("matchId", failure.getMatchId());
        return problem;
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
     * Возвращает 403 при запрете, 404 при отсутствии связи или 409 при совпадении реквизитов.
     *
     * @param failure причина отказа операции со стадионом
     * @return ответ с кодом ошибки операции
     */
    @ExceptionHandler(StadiumAccessException.class)
    public ProblemDetail stadiumAccess(StadiumAccessException failure) {
        var status = switch (failure.getReason()) {
            case STADIUM_NOT_LINKED, STADIUM_WINDOW_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case STADIUM_OWNER_REQUIRED -> HttpStatus.FORBIDDEN;
            case STADIUM_IDENTITY_CONFLICT -> HttpStatus.CONFLICT;
        };
        return ProblemDetail.forStatusAndDetail(status, failure.getMessage());
    }
}
