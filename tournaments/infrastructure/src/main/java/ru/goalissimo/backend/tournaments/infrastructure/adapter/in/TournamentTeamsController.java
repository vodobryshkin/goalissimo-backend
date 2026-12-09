package ru.goalissimo.backend.tournaments.infrastructure.adapter.in;

import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.goalissimo.backend.tournaments.application.dto.TournamentTeam;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentTeamsInPort;
import ru.goalissimo.backend.tournaments.infrastructure.dto.web.TournamentTeamResponse;
import ru.goalissimo.backend.tournaments.infrastructure.dto.web.TournamentTeamsResponse;

/**
 * HTTP-операции организатора с составом турнира.
 */
@RestController
@PreAuthorize("hasAuthority('ROLE_ORGANIZER')")
public class TournamentTeamsController {

    private final TournamentTeamsInPort teams;

    /**
     * Создаёт контроллер состава турнира.
     *
     * @param teams сценарии работы с участниками
     */
    public TournamentTeamsController(TournamentTeamsInPort teams) {
        this.teams = teams;
    }

    /**
     * Возвращает организатору состав турнира и доступные команды.
     *
     * @param tournamentId идентификатор турнира
     * @param userId идентификатор пользователя из проверенного JWT
     * @return 200 с двумя списками команд, 400 при некорректном идентификаторе,
     *         401 без действительного JWT, 403 при отказе в доступе или 404 при отсутствии турнира
     * @ignoreParams userId
     */
    @GetMapping("/api/v1/tournaments/{tournamentId}/teams")
    public TournamentTeamsResponse list(
            @PathVariable("tournamentId") @Positive long tournamentId,
            @AuthenticationPrincipal(expression = "claims['user_id']") Number userId
    ) {
        var result = teams.list(userId.longValue(), tournamentId);
        return new TournamentTeamsResponse(responses(result.getParticipants()),
                responses(result.getAvailableTeams()));
    }

    /**
     * Добавляет команду до начала турнира. Повторный запрос возвращает текущий состав.
     *
     * @param tournamentId идентификатор турнира
     * @param teamId идентификатор команды
     * @param userId идентификатор пользователя из проверенного JWT
     * @return 200 с текущим составом, 400 при некорректном идентификаторе, 401 без действительного
     *         JWT, 403 при отказе в доступе, 404 при отсутствии турнира или команды,
     *         409 после наступления даты начала
     * @ignoreParams userId
     */
    @PutMapping("/api/v1/tournaments/{tournamentId}/teams/{teamId}")
    public List<TournamentTeamResponse> add(
            @PathVariable("tournamentId") @Positive long tournamentId,
            @PathVariable("teamId") @Positive long teamId,
            @AuthenticationPrincipal(expression = "claims['user_id']") Number userId
    ) {
        return responses(teams.add(userId.longValue(), tournamentId, teamId));
    }

    private static List<TournamentTeamResponse> responses(List<TournamentTeam> teams) {
        return teams.stream().map(team -> new TournamentTeamResponse(team.getId(), team.getTitle()))
                .toList();
    }
}
