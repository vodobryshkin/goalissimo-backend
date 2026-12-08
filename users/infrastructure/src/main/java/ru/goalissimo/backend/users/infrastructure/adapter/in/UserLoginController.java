package ru.goalissimo.backend.users.infrastructure.adapter.in;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ru.goalissimo.backend.users.application.dto.UserSessionResult;
import ru.goalissimo.backend.users.application.exception.InvalidRefreshToken;
import ru.goalissimo.backend.users.application.port.in.UserLoginInPort;
import ru.goalissimo.backend.users.application.port.in.UserSessionInPort;
import ru.goalissimo.backend.users.infrastructure.adapter.out.JwtAccessTokenIssuer;
import ru.goalissimo.backend.users.infrastructure.dto.web.AuthenticatedUserResponse;
import ru.goalissimo.backend.users.infrastructure.dto.web.RefreshTokenRequest;
import ru.goalissimo.backend.users.infrastructure.dto.web.UserLoginRequest;

/**
 * HTTP-операции входа и получения данных текущего пользователя.
 */
@RestController
public class UserLoginController {

    /**
     * Путь входа по логину и паролю.
     */
    public static final String LOGIN_PATH = "/api/v1/auth/login";

    /**
     * Путь просмотра данных текущего пользователя.
     */
    public static final String ME_PATH = "/api/v1/auth/me";

    /**
     * Путь обновления токенов текущего сеанса.
     */
    public static final String REFRESH_PATH = "/api/v1/auth/refresh";

    /**
     * Путь завершения текущего сеанса.
     */
    public static final String LOGOUT_PATH = "/api/v1/auth/logout";

    private static final String REFRESH_HEADER = "X-Refresh-Token";

    private final UserLoginInPort loginUseCase;
    private final UserSessionInPort sessions;
    private final JwtAccessTokenIssuer tokens;

    /**
     * Создаёт контроллер входа.
     *
     * @param loginUseCase сценарий проверки учётных данных
     * @param sessions сценарий управления сеансами
     * @param tokens выпуск токенов доступа
     */
    public UserLoginController(
            UserLoginInPort loginUseCase, UserSessionInPort sessions, JwtAccessTokenIssuer tokens
    ) {
        this.loginUseCase = loginUseCase;
        this.sessions = sessions;
        this.tokens = tokens;
    }

    /**
     * Проверяет учётные данные, открывает сеанс и выдаёт токены в заголовках ответа.
     *
     * @param request логин и пароль
     * @param response HTTP-ответ для передачи токенов доступа и обновления
     * @return 200 с данными пользователя, 400 при неверном запросе или 401 при отказе во входе
     */
    @PostMapping(LOGIN_PATH)
    public AuthenticatedUserResponse login(
            @Valid @RequestBody UserLoginRequest request, HttpServletResponse response
    ) {
        var user = loginUseCase.login(request.getUsername(), request.getPassword());
        return sessionResponse(sessions.open(user), response);
    }

    /**
     * Обновляет токены текущего сеанса и возвращает актуальные роли.
     *
     * @param request секрет текущего сеанса
     * @param response HTTP-ответ для передачи новых токенов
     * @return 200 с данными пользователя, 400 при неверном запросе или 401 при отказе в обновлении
     * @throws InvalidRefreshToken если секрет или сеанс больше не действуют
     */
    @PostMapping(REFRESH_PATH)
    public AuthenticatedUserResponse refresh(
            @Valid @RequestBody RefreshTokenRequest request, HttpServletResponse response
    ) {
        return sessionResponse(sessions.refresh(request.getRefreshToken()), response);
    }

    /**
     * Отзывает возможность обновления текущего сеанса и возвращает 204.
     * Выданный JWT доступа действует до истечения его срока.
     * Возвращает 400 при неверном запросе и 401 при отказе в выходе.
     *
     * @param request секрет текущего сеанса
     * @throws InvalidRefreshToken если действующий сеанс не найден
     */
    @PostMapping(LOGOUT_PATH)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@Valid @RequestBody RefreshTokenRequest request) {
        sessions.logout(request.getRefreshToken());
    }

    /**
     * Возвращает данные текущего пользователя с базовой ролью.
     *
     * @param authentication данные проверенного JWT
     * @return 200 с данными пользователя, 401 при отсутствии действительного токена
     *         или 403 при отсутствии базовой роли
     * @ignoreParams authentication
     */
    @GetMapping(ME_PATH)
    public AuthenticatedUserResponse currentUser(JwtAuthenticationToken authentication) {
        Number userId = authentication.getToken().getClaim(JwtAccessTokenIssuer.USER_ID);
        var roles = authentication.getToken().getClaimAsStringList(JwtAccessTokenIssuer.ROLES);
        return new AuthenticatedUserResponse(userId.longValue(), authentication.getName(), roles);
    }

    private AuthenticatedUserResponse sessionResponse(
            UserSessionResult session, HttpServletResponse response
    ) {
        var user = session.getUser();
        response.setHeader(HttpHeaders.AUTHORIZATION, "Bearer " + tokens.issue(user));
        response.setHeader(REFRESH_HEADER, session.getRefreshToken());
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        return new AuthenticatedUserResponse(
                user.getId(), user.getUsername(), user.getRoles().stream().map(Enum::name)
                        .sorted().toList()
        );
    }
}
