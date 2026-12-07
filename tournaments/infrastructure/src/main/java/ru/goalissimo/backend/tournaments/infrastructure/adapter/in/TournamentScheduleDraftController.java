package ru.goalissimo.backend.tournaments.infrastructure.adapter.in;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import ru.goalissimo.backend.tournaments.application.dto.RescheduleMatchCommand;
import ru.goalissimo.backend.tournaments.application.dto.ScheduleDraft;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentScheduleDraftInPort;
import ru.goalissimo.backend.tournaments.infrastructure.dto.web.GenerateScheduleRequest;
import ru.goalissimo.backend.tournaments.infrastructure.dto.web.RescheduleMatchRequest;
import ru.goalissimo.backend.tournaments.infrastructure.dto.web.ScheduleDraftResponse;
import ru.goalissimo.backend.tournaments.infrastructure.dto.web.ScheduledMatchResponse;

/**
 * Управляет черновиком расписания владельца турнира.
 */
@RestController
@PreAuthorize("hasAuthority('ROLE_ORGANIZER')")
public class TournamentScheduleDraftController {

    private static final String TOURNAMENT_ID = "tournamentId";
    private static final String DRAFT_ID = "draftId";
    private static final String USER_ID_CLAIM = "claims['user_id']";

    private final TournamentScheduleDraftInPort drafts;

    /**
     * Создаёт контроллер черновиков расписания.
     *
     * @param drafts сценарии чернового расписания
     */
    public TournamentScheduleDraftController(TournamentScheduleDraftInPort drafts) {
        this.drafts = drafts;
    }

    /**
     * Сохраняет рассчитанные матчи как новый черновик.
     *
     * @param tournamentId идентификатор турнира
     * @param request продолжительность матча
     * @param userId идентификатор пользователя из JWT
     * @return 200 с черновиком, 400 при ошибке запроса, 401 без JWT, 403 при запрете,
     *         404 без турнира или 409 при отказе расчёта
     * @ignoreParams userId
     */
    @PostMapping("/api/v1/tournaments/{tournamentId}/schedule/drafts")
    public ScheduleDraftResponse generate(
            @PathVariable(TOURNAMENT_ID) @Positive long tournamentId,
            @Valid @RequestBody GenerateScheduleRequest request,
            @AuthenticationPrincipal(expression = USER_ID_CLAIM) Number userId
    ) {
        return response(drafts.generateDraft(
                userId.longValue(), tournamentId, request.getDurationMinutes()));
    }

    /**
     * Возвращает рабочую версию расписания владельцу.
     *
     * @param tournamentId идентификатор турнира
     * @param userId идентификатор пользователя из JWT
     * @return 200 с черновиком, 400 при ошибке параметра, 401 без JWT, 403 при запрете
     *         или 404 при отсутствии турнира либо черновика
     * @ignoreParams userId
     */
    @GetMapping("/api/v1/tournaments/{tournamentId}/schedule/drafts")
    public ScheduleDraftResponse get(
            @PathVariable(TOURNAMENT_ID) @Positive long tournamentId,
            @AuthenticationPrincipal(expression = USER_ID_CLAIM) Number userId
    ) {
        return response(drafts.get(userId.longValue(), tournamentId));
    }

    /**
     * Переносит матч черновика с сохранением длительности.
     *
     * @param tournamentId идентификатор турнира
     * @param draftId идентификатор черновика
     * @param matchId идентификатор матча черновика
     * @param request новый стадион и время начала
     * @param userId идентификатор пользователя из JWT
     * @return 200 с изменённым черновиком, 400 при ошибке запроса, 401 без JWT,
     *         403 при запрете, 404 при отсутствии данных или 409 при конфликте либо устаревании
     * @ignoreParams userId
     */
    @PutMapping("/api/v1/tournaments/{tournamentId}/schedule/drafts/{draftId}/matches/{matchId}")
    public ScheduleDraftResponse move(
            @PathVariable(TOURNAMENT_ID) @Positive long tournamentId,
            @PathVariable(DRAFT_ID) @Positive long draftId,
            @PathVariable("matchId") @Positive long matchId,
            @Valid @RequestBody RescheduleMatchRequest request,
            @AuthenticationPrincipal(expression = USER_ID_CLAIM) Number userId
    ) {
        var command = new RescheduleMatchCommand(request.getStadiumId(),
                request.getStart().toInstant());
        return response(drafts.move(userId.longValue(), tournamentId, draftId, matchId, command));
    }

    /**
     * Публикует проверенные матчи и закрывает рабочую версию.
     *
     * @param tournamentId идентификатор турнира
     * @param draftId идентификатор черновика
     * @param userId идентификатор пользователя из JWT
     * @return 200 с актуальным расписанием, 400 при ошибке параметра, 401 без JWT,
     *         403 при запрете, 404 при отсутствии данных или 409 при конфликте либо устаревании
     * @ignoreParams userId
     */
    @PutMapping("/api/v1/tournaments/{tournamentId}/schedule/drafts/{draftId}/publication")
    public List<ScheduledMatchResponse> publish(
            @PathVariable(TOURNAMENT_ID) @Positive long tournamentId,
            @PathVariable(DRAFT_ID) @Positive long draftId,
            @AuthenticationPrincipal(expression = USER_ID_CLAIM) Number userId
    ) {
        return drafts.publish(userId.longValue(), tournamentId, draftId).stream()
                .map(TournamentScheduleController::response).toList();
    }

    private static ScheduleDraftResponse response(ScheduleDraft draft) {
        return new ScheduleDraftResponse(draft.getId(), draft.getMatches().stream()
                .map(TournamentScheduleController::response).toList());
    }
}
