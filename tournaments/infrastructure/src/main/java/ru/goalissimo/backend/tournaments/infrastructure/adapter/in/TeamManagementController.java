package ru.goalissimo.backend.tournaments.infrastructure.adapter.in;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ru.goalissimo.backend.tournaments.application.dto.CreateTeamCommand;
import ru.goalissimo.backend.tournaments.application.dto.TeamDetails;
import ru.goalissimo.backend.tournaments.application.dto.TeamPlayer;
import ru.goalissimo.backend.tournaments.application.dto.TeamRosterResult;
import ru.goalissimo.backend.tournaments.application.port.in.TeamRosterInPort;
import ru.goalissimo.backend.tournaments.application.port.in.TeamSetupInPort;
import ru.goalissimo.backend.tournaments.infrastructure.dto.web.CreateTeamRequest;
import ru.goalissimo.backend.tournaments.infrastructure.dto.web.TeamDetailsResponse;
import ru.goalissimo.backend.tournaments.infrastructure.dto.web.TeamPlayerResponse;
import ru.goalissimo.backend.tournaments.infrastructure.dto.web.TeamRosterResponse;

/**
 * HTTP-операции с командами и их составами.
 */
@RestController
public class TeamManagementController {

    private static final String USER_ID_CLAIM = "claims['user_id']";
    private static final String TEAM_ID = "teamId";
    private static final String COACH_ROLE = "hasAuthority('ROLE_COACH')";

    private final TeamSetupInPort setup;
    private final TeamRosterInPort rosters;

    /**
     * Создаёт контроллер управления командами.
     *
     * @param setup сценарии создания команды и назначения тренеров
     * @param rosters сценарии управления составом
     */
    public TeamManagementController(TeamSetupInPort setup, TeamRosterInPort rosters) {
        this.setup = setup;
        this.rosters = rosters;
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
            @AuthenticationPrincipal(expression = USER_ID_CLAIM) Number userId
    ) {
        var command = new CreateTeamCommand(
                request.getTitle(), request.getDescription(), request.getLogoLink());
        return details(setup.create(userId.longValue(), command));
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
            @PathVariable(TEAM_ID) @Positive long teamId,
            @PathVariable("coachUserId") @Positive long coachUserId,
            @AuthenticationPrincipal(expression = USER_ID_CLAIM) Number userId
    ) {
        setup.confirmCoach(userId.longValue(), teamId, coachUserId);
    }

    /**
     * Возвращает команду, её состав и список доступных футболистов.
     *
     * @param teamId идентификатор команды
     * @param userId идентификатор тренера из проверенного JWT
     * @return 200 с составом, 400 при ошибке параметров, 401 без JWT, 403 при запрете
     *         или 404 при отсутствии команды
     * @ignoreParams userId
     */
    @GetMapping("/api/v1/teams/{teamId}/roster")
    @PreAuthorize(COACH_ROLE)
    public TeamRosterResponse roster(
            @PathVariable(TEAM_ID) @Positive long teamId,
            @AuthenticationPrincipal(expression = USER_ID_CLAIM) Number userId
    ) {
        return response(rosters.get(userId.longValue(), teamId));
    }

    /**
     * Добавляет футболиста в состав команды и возвращает текущий состав при повторе.
     *
     * @param teamId идентификатор команды
     * @param playerId идентификатор футболиста
     * @param userId идентификатор тренера из проверенного JWT
     * @return 200 с составом, 400 при ошибке параметров, 401 без JWT, 403 при запрете
     *         или 404 при отсутствии команды либо футболиста
     * @ignoreParams userId
     */
    @PutMapping("/api/v1/teams/{teamId}/roster/{playerId}")
    @PreAuthorize(COACH_ROLE)
    public TeamRosterResponse addPlayer(
            @PathVariable(TEAM_ID) @Positive long teamId,
            @PathVariable("playerId") @Positive long playerId,
            @AuthenticationPrincipal(expression = USER_ID_CLAIM) Number userId
    ) {
        return response(rosters.add(userId.longValue(), teamId, playerId));
    }

    /**
     * Исключает футболиста из состава команды и возвращает текущий состав при повторе.
     *
     * @param teamId идентификатор команды
     * @param playerId идентификатор футболиста
     * @param userId идентификатор тренера из проверенного JWT
     * @return 200 с составом, 400 при ошибке параметров, 401 без JWT, 403 при запрете
     *         или 404 при отсутствии команды
     * @ignoreParams userId
     */
    @DeleteMapping("/api/v1/teams/{teamId}/roster/{playerId}")
    @PreAuthorize(COACH_ROLE)
    public TeamRosterResponse removePlayer(
            @PathVariable(TEAM_ID) @Positive long teamId,
            @PathVariable("playerId") @Positive long playerId,
            @AuthenticationPrincipal(expression = USER_ID_CLAIM) Number userId
    ) {
        return response(rosters.remove(userId.longValue(), teamId, playerId));
    }

    private static TeamRosterResponse response(TeamRosterResult result) {
        return new TeamRosterResponse(
                details(result.getTeam()),
                players(result.getPlayers()),
                players(result.getAvailablePlayers()));
    }

    private static TeamDetailsResponse details(TeamDetails team) {
        return new TeamDetailsResponse(
                team.getId(), team.getTitle(), team.getDescription(), team.getLogoLink());
    }

    private static List<TeamPlayerResponse> players(List<TeamPlayer> players) {
        return players.stream()
                .map(player -> new TeamPlayerResponse(player.getId(), player.getDisplayName()))
                .toList();
    }
}
