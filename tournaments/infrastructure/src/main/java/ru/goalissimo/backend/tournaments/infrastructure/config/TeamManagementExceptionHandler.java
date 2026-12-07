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
import ru.goalissimo.backend.tournaments.application.exception.TeamManagementException;
import ru.goalissimo.backend.tournaments.infrastructure.adapter.in.TeamManagementController;
import ru.goalissimo.backend.tournaments.infrastructure.adapter.in.TournamentRosterController;

/**
 * Преобразует ошибки управления командами в HTTP-ответы.
 */
@RestControllerAdvice(assignableTypes = {
    TeamManagementController.class, TournamentRosterController.class
})
public class TeamManagementExceptionHandler {

    /**
     * Возвращает 400 при некорректном запросе.
     *
     * @return ответ с кодом ошибки запроса
     */
    @ExceptionHandler({
        HandlerMethodValidationException.class, MethodArgumentTypeMismatchException.class,
        MethodArgumentNotValidException.class, HttpMessageNotReadableException.class
    })
    public ProblemDetail invalid() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "INVALID_TEAM_REQUEST");
    }

    /**
     * Возвращает 403 при отсутствии профиля организатора.
     *
     * @param failure ошибка проверки профиля
     * @return ответ с причиной отказа
     */
    @ExceptionHandler(OrganizerProfileNotFoundException.class)
    public ProblemDetail organizerMissing(OrganizerProfileNotFoundException failure) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, failure.getMessage());
    }

    /**
     * Возвращает 403 при отсутствии связи с тренером, 404 при отсутствии данных
     * или 409 при неполном составе.
     *
     * @param failure ошибка операции с командой
     * @return ответ с причиной отказа
     */
    @ExceptionHandler(TeamManagementException.class)
    public ProblemDetail teamFailure(TeamManagementException failure) {
        var status = switch (failure.getReason()) {
            case TEAM_COACH_REQUIRED -> HttpStatus.FORBIDDEN;
            case TEAM_NOT_FOUND, COACH_NOT_FOUND, PLAYER_NOT_FOUND,
                    TOURNAMENT_TEAM_NOT_PARTICIPATING -> HttpStatus.NOT_FOUND;
            case TEAM_ROSTER_TOO_SMALL -> HttpStatus.CONFLICT;
        };
        return ProblemDetail.forStatusAndDetail(status, failure.getMessage());
    }
}
