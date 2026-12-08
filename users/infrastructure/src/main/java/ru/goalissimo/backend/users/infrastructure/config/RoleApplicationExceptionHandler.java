package ru.goalissimo.backend.users.infrastructure.config;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import ru.goalissimo.backend.users.infrastructure.adapter.in.RoleApplicationController;

/**
 * Преобразует ошибки обработки заявок на роли в ответы HTTP.
 */
@RestControllerAdvice(assignableTypes = RoleApplicationController.class)
public class RoleApplicationExceptionHandler {

    /**
     * Возвращает 400 для некорректного тела запроса или идентификатора заявки.
     *
     * @return ошибка валидации запроса
     */
    @ExceptionHandler({
        MethodArgumentNotValidException.class, HttpMessageNotReadableException.class,
        MethodArgumentTypeMismatchException.class
    })
    public ProblemDetail invalidRequest() {
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "INVALID_ROLE_APPLICATION_REQUEST");
    }

    /**
     * Возвращает HTTP-статус для отказа в сценарии работы с заявками.
     *
     * @param exception отказ сценария
     * @return ответ с кодом причины отказа
     * @throws RuntimeException если исключение не входит в контракт сценария
     */
    @ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class})
    public ProblemDetail rejected(RuntimeException exception) {
        String code = exception.getMessage();
        HttpStatus status = switch (code) {
            case "ROLE_APPLICATION_REVIEW_FORBIDDEN", "SELF_REVIEW_FORBIDDEN" ->
                    HttpStatus.FORBIDDEN;
            case "ROLE_APPLICATION_NOT_FOUND", "ROLE_APPLICATION_APPLICANT_NOT_FOUND",
                    "TEAM_NOT_FOUND" -> HttpStatus.NOT_FOUND;
            case "ROLE_APPLICATION_ALREADY_PENDING", "ROLE_APPLICATION_ALREADY_REVIEWED",
                    "ROLE_ALREADY_GRANTED" -> HttpStatus.CONFLICT;
            case "ROLE_NOT_REQUESTABLE", "ROLE_PROFILE_MISMATCH", "ROLE_PROFILE_REQUIRED" ->
                    HttpStatus.BAD_REQUEST;
            case null, default -> throw exception;
        };
        return ProblemDetail.forStatusAndDetail(status, code);
    }
}
