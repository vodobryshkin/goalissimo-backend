package ru.goalissimo.backend.users.infrastructure.config;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import ru.goalissimo.backend.users.application.exception.RegistrationTeamNotFound;
import ru.goalissimo.backend.users.application.exception.UserEmailAlreadyExists;
import ru.goalissimo.backend.users.application.exception.UserNameAlreadyExist;
import ru.goalissimo.backend.users.infrastructure.adapter.in.UserRestController;

/**
 * Преобразует ошибки сценариев модуля пользователей в HTTP-ответы.
 */
@RestControllerAdvice(assignableTypes = UserRestController.class)
public class UserExceptionHandler {

    /**
     * Возвращает описание конфликта при регистрации с занятым логином или адресом.
     *
     * @param exception ошибка регистрации
     * @return ответ 409 с причиной конфликта
     */
    @ExceptionHandler({UserNameAlreadyExist.class, UserEmailAlreadyExists.class})
    public ProblemDetail handleRegistrationConflict(RuntimeException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, exception.getMessage());
    }

    /**
     * Возвращает код ошибки для некорректного запроса регистрации.
     *
     * @return ответ 400 с кодом ошибки
     */
    @ExceptionHandler({
        MethodArgumentNotValidException.class, HttpMessageNotReadableException.class
    })
    public ProblemDetail handleInvalidRegistrationRequest() {
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "INVALID_REGISTRATION_REQUEST"
        );
    }

    /**
     * Возвращает код ошибки, когда выбранная тренером команда отсутствует.
     *
     * @param exception ошибка регистрации тренера
     * @return ответ 404 с кодом ошибки
     */
    @ExceptionHandler(RegistrationTeamNotFound.class)
    public ProblemDetail handleMissingRegistrationTeam(RegistrationTeamNotFound exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
    }
}
