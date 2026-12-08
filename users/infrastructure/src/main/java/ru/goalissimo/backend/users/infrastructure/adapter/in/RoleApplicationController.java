package ru.goalissimo.backend.users.infrastructure.adapter.in;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ru.goalissimo.backend.users.application.dto.RoleApplicationResult;
import ru.goalissimo.backend.users.application.dto.RoleApplicationView;
import ru.goalissimo.backend.users.application.port.in.RoleApplicationInPort;
import ru.goalissimo.backend.users.domain.model.CoachProfile;
import ru.goalissimo.backend.users.domain.model.PlayerProfile;
import ru.goalissimo.backend.users.domain.model.RefereeProfile;
import ru.goalissimo.backend.users.domain.model.RoleProfile;
import ru.goalissimo.backend.users.domain.model.UserRole;
import ru.goalissimo.backend.users.infrastructure.adapter.out.JwtAccessTokenIssuer;
import ru.goalissimo.backend.users.infrastructure.dto.web.RoleApplicationDecisionRequest;
import ru.goalissimo.backend.users.infrastructure.dto.web.RoleApplicationRequest;
import ru.goalissimo.backend.users.infrastructure.dto.web.RoleApplicationResponse;

/**
 * HTTP-операции подачи, просмотра и рассмотрения заявок на роли.
 */
@RestController
public class RoleApplicationController {

    /**
     * Путь подачи заявки на дополнительную роль.
     */
    public static final String PATH = "/api/v1/users/role-applications";

    /**
     * Путь просмотра заявок текущего пользователя.
     */
    public static final String MINE_PATH = "/api/v1/users/role-applications/mine";

    /**
     * Путь очереди заявок для организатора.
     */
    public static final String PENDING_PATH = "/api/v1/users/role-applications/pending";

    /**
     * Путь принятия решения по указанной заявке.
     */
    public static final String DECISION_PATH =
            "/api/v1/users/role-applications/{applicationId}/decision";

    private final RoleApplicationInPort applications;

    /**
     * Создаёт контроллер заявок на роли.
     *
     * @param applications сценарии работы с заявками
     */
    public RoleApplicationController(RoleApplicationInPort applications) {
        this.applications = applications;
    }

    /**
     * Подаёт заявку от имени текущего пользователя.
     *
     * @param request роль и необязательный профиль
     * @param token проверенный токен заявителя
     * @return 201 с заявкой, 400 при неверном профиле, 401 без токена,
     *         404 при отсутствии команды или 409 при конфликте
     * @ignoreParams token
     */
    @PostMapping(PATH)
    @ResponseStatus(HttpStatus.CREATED)
    public RoleApplicationResponse submit(
            @Valid @RequestBody RoleApplicationRequest request, @AuthenticationPrincipal Jwt token
    ) {
        var result = applications.submit(
                userId(token), request.getRole(), requestedProfile(request));
        return response(result, null);
    }

    /**
     * Возвращает собственные заявки пользователя во всех состояниях.
     *
     * @param token проверенный токен заявителя
     * @return 200 со списком заявок или 401 без токена
     * @ignoreParams token
     */
    @GetMapping(MINE_PATH)
    public List<RoleApplicationResponse> mine(@AuthenticationPrincipal Jwt token) {
        return applications.mine(userId(token)).stream()
                .map(RoleApplicationController::response).toList();
    }

    /**
     * Возвращает ожидающие заявки организатору в порядке подачи.
     *
     * @param token проверенный токен организатора
     * @return 200 со списком заявок, 401 без токена или 403 при отсутствии прав
     * @ignoreParams token
     */
    @GetMapping(PENDING_PATH)
    public List<RoleApplicationResponse> pending(@AuthenticationPrincipal Jwt token) {
        return applications.pending(userId(token)).stream()
                .map(RoleApplicationController::response).toList();
    }

    /**
     * Принимает решение по ожидающей заявке.
     *
     * @param applicationId идентификатор заявки
     * @param request решение организатора
     * @param token проверенный токен организатора
     * @return 200 с решением, 400 при неверном запросе, 401 без токена, 403 при отказе в доступе,
     *         404 для отсутствующей заявки или команды, 409 для уже рассмотренной заявки
     * @ignoreParams token
     */
    @PostMapping(DECISION_PATH)
    public RoleApplicationResponse decide(
            @PathVariable("applicationId") long applicationId,
            @Valid @RequestBody RoleApplicationDecisionRequest request,
            @AuthenticationPrincipal Jwt token
    ) {
        var result = applications.review(userId(token), applicationId, request.getApproved());
        return response(result, null);
    }

    private static long userId(Jwt token) {
        Number id = token.getClaim(JwtAccessTokenIssuer.USER_ID);
        return id.longValue();
    }

    private static RoleProfile requestedProfile(RoleApplicationRequest request) {
        var role = request.getRole();
        var player = request.getPlayer();
        var coach = request.getCoach();
        var referee = request.getReferee();
        if ((player != null && role != UserRole.ROLE_PLAYER)
                || (coach != null && role != UserRole.ROLE_COACH)
                || (referee != null && role != UserRole.ROLE_REFEREE)) {
            throw new IllegalArgumentException("ROLE_PROFILE_MISMATCH");
        }
        if (player != null) {
            return new PlayerProfile(
                    player.getHeightMeters(), player.getWeightKilograms(), player.getHandedness());
        }
        if (coach != null) {
            return new CoachProfile(
                    coach.getTeamId(), coach.getQualificationLevel(), coach.getCoachesSince());
        }
        if (referee != null) {
            return new RefereeProfile(referee.getQualificationLevel(), referee.getRefereeSince());
        }
        return null;
    }

    private static RoleApplicationResponse response(RoleApplicationView view) {
        var profile = switch (view.getProfile()) {
            case PlayerProfile player -> new RoleApplicationResponse.Profile(
                    player.getHeightMeters(), player.getWeightKilograms(), player.getHandedness(),
                    null, null, null);
            case CoachProfile coach -> new RoleApplicationResponse.Profile(
                    null, null, null,
                    coach.getQualificationLevel(), coach.getCoachesSince(), coach.getTeamId());
            case RefereeProfile referee -> new RoleApplicationResponse.Profile(
                    null, null, null, referee.getQualificationLevel(), referee.getRefereeSince(),
                    null);
            case null -> null;
        };
        return response(view.getApplication(), profile);
    }

    private static RoleApplicationResponse response(
            RoleApplicationResult result, RoleApplicationResponse.Profile profile
    ) {
        return new RoleApplicationResponse(
                result.getId(), result.getApplicantId(), result.getRole(), result.getStatus(),
                profile);
    }
}
