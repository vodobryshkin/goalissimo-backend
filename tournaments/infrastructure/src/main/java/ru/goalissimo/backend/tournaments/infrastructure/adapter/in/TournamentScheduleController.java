package ru.goalissimo.backend.tournaments.infrastructure.adapter.in;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import ru.goalissimo.backend.tournaments.application.dto.ScheduledMatch;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentScheduleInPort;
import ru.goalissimo.backend.tournaments.infrastructure.dto.web.GenerateScheduleRequest;
import ru.goalissimo.backend.tournaments.infrastructure.dto.web.ScheduledMatchResponse;
import ru.goalissimo.backend.tournaments.infrastructure.dto.web.ScheduledStadiumResponse;
import ru.goalissimo.backend.tournaments.infrastructure.dto.web.TournamentTeamResponse;

/**
 * Генерирует и показывает актуальное расписание матчей турнира.
 */
@RestController
public class TournamentScheduleController {

    private static final String TOURNAMENT_ID = "tournamentId";
    private static final String USER_ID_CLAIM = "claims['user_id']";

    private final TournamentScheduleInPort schedule;

    /**
     * Создаёт контроллер расписания турнира.
     *
     * @param schedule сценарии генерации и просмотра матчей
     */
    public TournamentScheduleController(TournamentScheduleInPort schedule) {
        this.schedule = schedule;
    }

    /**
     * Генерирует и сохраняет матчи турнира из подтверждённой жеребьёвки.
     *
     * @param tournamentId идентификатор турнира
     * @param request продолжительность матча
     * @param userId идентификатор организатора из JWT
     * @return 200 с сохранёнными матчами, 400 при ошибке запроса, 401 без JWT,
     *         403 при запрете, 404 без турнира или 409 при отказе генерации
     * @ignoreParams userId
     */
    @PreAuthorize("hasAuthority('ROLE_ORGANIZER')")
    @PostMapping("/api/v1/tournaments/{tournamentId}/schedule")
    public List<ScheduledMatchResponse> generate(
            @PathVariable(TOURNAMENT_ID) @Positive long tournamentId,
            @Valid @RequestBody GenerateScheduleRequest request,
            @AuthenticationPrincipal(expression = USER_ID_CLAIM) Number userId
    ) {
        return schedule.generate(userId.longValue(), tournamentId, request.getDurationMinutes())
                .stream().map(TournamentScheduleController::response).toList();
    }

    /**
     * Возвращает владельцу или участнику актуальные матчи с командами, временем и площадками.
     *
     * @param tournamentId идентификатор турнира
     * @param userId идентификатор пользователя из JWT
     * @return 200 со списком, 400 при ошибке параметра, 401 без JWT, 403 при запрете
     *         или 404 при отсутствии турнира. До генерации список пуст
     * @ignoreParams userId
     */
    @PreAuthorize("hasAnyAuthority('ROLE_ORGANIZER', 'ROLE_COACH', 'ROLE_PLAYER')")
    @GetMapping("/api/v1/tournaments/{tournamentId}/schedule")
    public List<ScheduledMatchResponse> list(
            @PathVariable(TOURNAMENT_ID) @Positive long tournamentId,
            @AuthenticationPrincipal(expression = USER_ID_CLAIM) Number userId
    ) {
        return schedule.list(userId.longValue(), tournamentId)
                .stream().map(TournamentScheduleController::response).toList();
    }

    private static ScheduledMatchResponse response(ScheduledMatch match) {
        var placement = match.getPlacement();
        var pair = placement.getPair();
        var details = match.getStadium();
        var first = new TournamentTeamResponse(pair.getFirstTeamId(), match.getFirstTeamTitle());
        var second = new TournamentTeamResponse(pair.getSecondTeamId(), match.getSecondTeamTitle());
        var stadium = new ScheduledStadiumResponse(placement.getStadiumId(), details.getTitle(),
                details.getCity(), details.getAddress());
        return new ScheduledMatchResponse(match.getId(), first, second, stadium,
                placement.getStart(), placement.getEnd());
    }
}
