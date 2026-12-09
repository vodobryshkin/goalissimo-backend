package ru.goalissimo.backend.tournaments.infrastructure.config;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import ru.goalissimo.backend.tournaments.application.exception.TournamentApplicationForbiddenException;
import ru.goalissimo.backend.tournaments.application.exception.TournamentNotFoundException;
import ru.goalissimo.backend.tournaments.infrastructure.adapter.in.TournamentApplicationController;

/**
 * Преобразует ошибки подачи заявки на участие в HTTP-ответы.
 */
@RestControllerAdvice(assignableTypes = TournamentApplicationController.class)
public class TournamentApplicationExceptionHandler {

    /**
     * Возвращает 400 при некорректном пути или теле запроса.
     *
     * @return ответ с кодом ошибки запроса
     */
    @ExceptionHandler({
        HandlerMethodValidationException.class, MethodArgumentTypeMismatchException.class,
        HttpMessageNotReadableException.class, MethodArgumentNotValidException.class
    })
    public ProblemDetail invalidRequest() {
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "INVALID_TOURNAMENT_APPLICATION_REQUEST");
    }

    /**
     * Возвращает 403 при отсутствии подтверждённой связи тренера с командой.
     *
     * @param exception отказ проверки права представлять команду
     * @return ответ с причиной отказа
     */
    @ExceptionHandler(TournamentApplicationForbiddenException.class)
    public ProblemDetail forbidden(TournamentApplicationForbiddenException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, exception.getMessage());
    }

    /**
     * Возвращает 404 при отсутствии выбранного турнира.
     *
     * @param exception ошибка поиска турнира
     * @return ответ с причиной отказа
     */
    @ExceptionHandler(TournamentNotFoundException.class)
    public ProblemDetail notFound(TournamentNotFoundException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
    }
}
