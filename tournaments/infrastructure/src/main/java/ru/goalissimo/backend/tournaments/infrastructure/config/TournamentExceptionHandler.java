package ru.goalissimo.backend.tournaments.infrastructure.config;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import ru.goalissimo.backend.tournaments.application.exception.OrganizerProfileNotFoundException;
import ru.goalissimo.backend.tournaments.infrastructure.adapter.in.TournamentController;

/**
 * Преобразует ошибки создания турнира в HTTP-ответы.
 */
@RestControllerAdvice(assignableTypes = TournamentController.class)
public class TournamentExceptionHandler {

    /**
     * Возвращает 400 при некорректном теле запроса.
     *
     * @return ответ с кодом ошибки запроса
     */
    @ExceptionHandler({
        MethodArgumentNotValidException.class, HttpMessageNotReadableException.class
    })
    public ProblemDetail invalidRequest() {
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "INVALID_TOURNAMENT_REQUEST");
    }

    /**
     * Возвращает 400 при нарушении правил создания турнира.
     *
     * @param exception причина отказа
     * @return ответ с кодом ошибки параметров турнира
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail invalidTournament(IllegalArgumentException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    /**
     * Возвращает 403, если у пользователя нет профиля организатора.
     *
     * @param exception ошибка поиска профиля
     * @return ответ с кодом причины отказа
     */
    @ExceptionHandler(OrganizerProfileNotFoundException.class)
    public ProblemDetail missingOrganizer(OrganizerProfileNotFoundException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, exception.getMessage());
    }
}
