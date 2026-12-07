package ru.goalissimo.backend.tournaments.infrastructure.adapter.in;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ru.goalissimo.backend.tournaments.application.dto.CreateTeamCommand;
import ru.goalissimo.backend.tournaments.application.port.in.TeamSetupInPort;
import ru.goalissimo.backend.tournaments.infrastructure.dto.web.CreateTeamRequest;
import ru.goalissimo.backend.tournaments.infrastructure.dto.web.TeamDetailsResponse;

/**
 * HTTP-операции с командами и их составами.
 */
@RestController
public class TeamManagementController {

    private final TeamSetupInPort setup;

    /**
     * Создаёт контроллер управления командами.
     *
     * @param setup сценарии создания команды и назначения тренеров
     */
    public TeamManagementController(TeamSetupInPort setup) {
        this.setup = setup;
    }

    /**
     * Создаёт команду по запросу организатора.
     *
     * @param request сведения о команде
     * @param userId идентификатор пользователя из проверенного JWT
     * @return 201 с командой, 400 при ошибке запроса, 401 без JWT или 403 при запрете
     * @ignoreParams userId
     */
    @PostMapping("/api/v1/teams")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('ROLE_ORGANIZER')")
    public TeamDetailsResponse create(
            @Valid @RequestBody CreateTeamRequest request,
            @AuthenticationPrincipal(expression = "claims['user_id']") Number userId
    ) {
        var command = new CreateTeamCommand(
                request.getTitle(), request.getDescription(), request.getLogoLink());
        var team = setup.create(userId.longValue(), command);
        return new TeamDetailsResponse(
                team.getId(), team.getTitle(), team.getDescription(), team.getLogoLink());
    }

    /**
     * Подтверждает тренера команды. Возвращает 204 после первого и повторного запроса.
     * Отклоняет запрос со статусом 400 при ошибке параметров, 401 без JWT, 403 при запрете
     * или 404 при отсутствии команды либо профиля тренера.
     *
     * @param teamId идентификатор команды
     * @param coachUserId идентификатор пользователя с профилем тренера
     * @param userId идентификатор организатора из проверенного JWT
     * @ignoreParams userId
     */
    @PutMapping("/api/v1/teams/{teamId}/coaches/{coachUserId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('ROLE_ORGANIZER')")
    public void confirmCoach(
            @PathVariable("teamId") @Positive long teamId,
            @PathVariable("coachUserId") @Positive long coachUserId,
            @AuthenticationPrincipal(expression = "claims['user_id']") Number userId
    ) {
        setup.confirmCoach(userId.longValue(), teamId, coachUserId);
    }
}
