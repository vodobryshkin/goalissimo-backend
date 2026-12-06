package ru.goalissimo.backend.users.infrastructure.adapter.in;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import ru.goalissimo.backend.users.application.port.in.UserLoginInPort;
import ru.goalissimo.backend.users.infrastructure.adapter.out.JwtAccessTokenIssuer;
import ru.goalissimo.backend.users.infrastructure.dto.web.AuthenticatedUserResponse;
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

    private final UserLoginInPort loginUseCase;
    private final JwtAccessTokenIssuer tokens;

    /**
     * Создаёт контроллер входа.
     *
     * @param loginUseCase сценарий проверки учётных данных
     * @param tokens выпуск токенов доступа
     */
    public UserLoginController(UserLoginInPort loginUseCase, JwtAccessTokenIssuer tokens) {
        this.loginUseCase = loginUseCase;
        this.tokens = tokens;
    }

    /**
     * Проверяет учётные данные и выдаёт JWT в заголовке Authorization.
     *
     * @param request логин и пароль
     * @param response HTTP-ответ для передачи Bearer-токена
     * @return 200 с данными пользователя, 400 при неверном запросе или 401 при отказе во входе
     */
    @PostMapping(LOGIN_PATH)
    public AuthenticatedUserResponse login(
            @Valid @RequestBody UserLoginRequest request, HttpServletResponse response
    ) {
        var user = loginUseCase.login(request.getUsername(), request.getPassword());
        response.setHeader(HttpHeaders.AUTHORIZATION, "Bearer " + tokens.issue(user));
        return new AuthenticatedUserResponse(
                user.getId(), user.getUsername(), user.getRoles().stream().map(Enum::name)
                        .sorted().toList()
        );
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
}
