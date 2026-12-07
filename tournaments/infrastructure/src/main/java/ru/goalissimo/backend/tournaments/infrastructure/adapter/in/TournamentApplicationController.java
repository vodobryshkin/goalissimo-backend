package ru.goalissimo.backend.tournaments.infrastructure.adapter.in;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import ru.goalissimo.backend.tournaments.application.port.in.SubmitTournamentApplicationInPort;
import ru.goalissimo.backend.tournaments.infrastructure.dto.web.TournamentApplicationRequest;
import ru.goalissimo.backend.tournaments.infrastructure.dto.web.TournamentApplicationResponse;

/**
 * HTTP-операция подачи заявки тренером на участие в турнире.
 */
@RestController
public class TournamentApplicationController {

    private final SubmitTournamentApplicationInPort applications;

    /**
     * Создаёт контроллер подачи заявок на участие.
     *
     * @param applications сценарий подачи заявки
     */
    public TournamentApplicationController(SubmitTournamentApplicationInPort applications) {
        this.applications = applications;
    }

    /**
     * Регистрирует заявку команды на участие. При повторе возвращает существующую заявку.
     *
     * @param tournamentId идентификатор турнира
     * @param request идентификатор команды тренера
     * @param userId идентификатор пользователя из проверенного JWT
     * @return 200 с заявкой, 400 при некорректном запросе, 401 без действительного JWT,
     *         403 при отказе в доступе или 404 при отсутствии турнира
     * @ignoreParams userId
     */
    @PostMapping("/api/v1/tournaments/{tournamentId}/team-applications")
    @PreAuthorize("hasAuthority('ROLE_COACH')")
    public TournamentApplicationResponse submit(
            @PathVariable("tournamentId") @Positive long tournamentId,
            @Valid @RequestBody TournamentApplicationRequest request,
            @AuthenticationPrincipal(expression = "claims['user_id']") Number userId
    ) {
        var result = applications.submit(userId.longValue(), tournamentId, request.getTeamId());
        return new TournamentApplicationResponse(
                result.getId(), result.getTournamentId(), result.getTeamId());
    }
}
