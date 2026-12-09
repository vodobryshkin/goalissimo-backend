package ru.goalissimo.backend.tournaments.infrastructure.config;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import ru.goalissimo.backend.tournaments.application.exception.DrawStateException;
import ru.goalissimo.backend.tournaments.application.exception.OrganizerProfileNotFoundException;
import ru.goalissimo.backend.tournaments.application.exception.TournamentNotFoundException;
import ru.goalissimo.backend.tournaments.application.exception.TournamentTeamNotFoundException;
import ru.goalissimo.backend.tournaments.application.exception.TournamentTeamNotParticipatingException;
import ru.goalissimo.backend.tournaments.domain.exception.TournamentAlreadyStartedException;
import ru.goalissimo.backend.tournaments.domain.exception.TournamentOrganizerMismatchException;
import ru.goalissimo.backend.tournaments.infrastructure.adapter.in.TournamentTeamsController;

/**
 * Преобразует ошибки работы с составом в HTTP-ответы.
 */
@RestControllerAdvice(assignableTypes = TournamentTeamsController.class)
public class TournamentTeamsExceptionHandler {

    /**
     * Возвращает 400 при некорректном идентификаторе турнира или команды.
     *
     * @return ответ с кодом ошибки параметров
     */
    @ExceptionHandler({
        HandlerMethodValidationException.class, MethodArgumentTypeMismatchException.class
    })
    public ProblemDetail invalidRequest() {
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "INVALID_TOURNAMENT_TEAMS_REQUEST");
    }

    /**
     * Возвращает 403 при отсутствии права доступа к составу турнира.
     *
     * @param exception отказ проверки профиля организатора
     * @return ответ с причиной отказа
     */
    @ExceptionHandler({
        OrganizerProfileNotFoundException.class, TournamentOrganizerMismatchException.class
    })
    public ProblemDetail forbidden(RuntimeException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, exception.getMessage());
    }

    /**
     * Возвращает 404 при отсутствии турнира, команды или её участия в турнире.
     *
     * @param exception ошибка поиска
     * @return ответ с кодом причины отказа
     */
    @ExceptionHandler({
        TournamentNotFoundException.class, TournamentTeamNotFoundException.class,
        TournamentTeamNotParticipatingException.class
    })
    public ProblemDetail notFound(RuntimeException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    /**
     * Возвращает 409 после начала турнира или утверждения его жеребьёвки.
     *
     * @param exception причина запрета изменения состава
     * @return ответ с кодом причины отказа
     */
    @ExceptionHandler({TournamentAlreadyStartedException.class, DrawStateException.class})
    public ProblemDetail conflict(RuntimeException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, exception.getMessage());
    }
}
