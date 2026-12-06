package ru.goalissimo.backend.users.infrastructure.config;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import ru.goalissimo.backend.users.application.exception.UserNameAlreadyExist;

/**
 * Преобразует ошибки сценариев модуля пользователей в HTTP-ответы.
 */
@RestControllerAdvice
public class UserExceptionHandler {

    /**
     * Возвращает описание конфликта при регистрации с занятым логином.
     *
     * @param exception ошибка регистрации
     * @return ответ 409 с причиной конфликта
     */
    @ExceptionHandler(UserNameAlreadyExist.class)
    public ProblemDetail handleUsernameAlreadyExists(UserNameAlreadyExist exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, exception.getMessage());
    }
}
