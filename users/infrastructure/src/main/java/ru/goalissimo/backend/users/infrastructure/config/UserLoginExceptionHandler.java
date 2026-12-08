package ru.goalissimo.backend.users.infrastructure.config;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import ru.goalissimo.backend.users.application.exception.InvalidLoginCredentials;
import ru.goalissimo.backend.users.application.exception.InvalidRefreshToken;
import ru.goalissimo.backend.users.infrastructure.adapter.in.UserLoginController;

/**
 * Преобразует ошибки входа в HTTP-ответы.
 */
@RestControllerAdvice(assignableTypes = UserLoginController.class)
public class UserLoginExceptionHandler {

    /**
     * Возвращает единый отказ для неизвестного логина и неверного пароля.
     *
     * @param exception отказ во входе
     * @return ответ 401 с кодом ошибки
     */
    @ExceptionHandler(InvalidLoginCredentials.class)
    public ProblemDetail handleInvalidCredentials(InvalidLoginCredentials exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, exception.getMessage());
    }

    /**
     * Возвращает общий отказ для недействительных секретов обновления.
     *
     * @param exception отказ в обновлении или выходе
     * @return ответ 401 с кодом ошибки
     */
    @ExceptionHandler(InvalidRefreshToken.class)
    public ProblemDetail handleInvalidRefreshToken(InvalidRefreshToken exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, exception.getMessage());
    }

    /**
     * Возвращает код ошибки для запроса, который не прошёл валидацию.
     *
     * @param request HTTP-запрос с неверным телом
     * @return ответ 400 с кодом ошибки
     */
    @ExceptionHandler({
        MethodArgumentNotValidException.class, HttpMessageNotReadableException.class
    })
    public ProblemDetail handleInvalidLoginRequest(HttpServletRequest request) {
        String code = request.getRequestURI().endsWith(UserLoginController.LOGIN_PATH)
                ? "INVALID_LOGIN_REQUEST" : "INVALID_SESSION_REQUEST";
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, code);
    }
}
