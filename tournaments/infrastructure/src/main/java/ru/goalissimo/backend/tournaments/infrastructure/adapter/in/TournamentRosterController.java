package ru.goalissimo.backend.tournaments.infrastructure.adapter.in;

import jakarta.validation.constraints.Positive;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.goalissimo.backend.tournaments.application.port.in.ConfirmTournamentRosterInPort;
import ru.goalissimo.backend.tournaments.infrastructure.dto.web.TournamentRosterResponse;

/**
 * HTTP-операция утверждения состава команды на турнир.
 */
@RestController
@PreAuthorize("hasAuthority('ROLE_COACH')")
public class TournamentRosterController {

    private final ConfirmTournamentRosterInPort confirmations;

    /**
     * Создаёт контроллер утверждения составов.
     *
     * @param confirmations сценарий подтверждения состава для турнира
     */
    public TournamentRosterController(ConfirmTournamentRosterInPort confirmations) {
        this.confirmations = confirmations;
    }

    /**
     * Утверждает состав команды и возвращает сохранённый снимок при повторе.
     *
     * @param tournamentId идентификатор турнира
     * @param teamId идентификатор команды
     * @param userId идентификатор тренера из проверенного JWT
     * @return 200 со снимком, 400 при ошибке параметров, 401 без JWT, 403 при запрете,
     *         404 при отсутствии команды или участия, 409 при неполном составе
     * @ignoreParams userId
     */
    @PutMapping("/api/v1/tournaments/{tournamentId}/teams/{teamId}/roster")
    public TournamentRosterResponse confirm(
            @PathVariable("tournamentId") @Positive long tournamentId,
            @PathVariable("teamId") @Positive long teamId,
            @AuthenticationPrincipal(expression = "claims['user_id']") Number userId
    ) {
        var result = confirmations.confirm(userId.longValue(), tournamentId, teamId);
        return new TournamentRosterResponse(
                result.getTournamentId(), result.getTeamId(), result.getPlayerIds());
    }
}
