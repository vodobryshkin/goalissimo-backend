package ru.goalissimo.backend.tournaments.infrastructure.adapter.in;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import ru.goalissimo.backend.tournaments.application.dto.DrawSnapshot;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentDrawInPort;
import ru.goalissimo.backend.tournaments.infrastructure.dto.web.StartTournamentDrawRequest;
import ru.goalissimo.backend.tournaments.infrastructure.dto.web.TournamentDrawLayoutResponse;
import ru.goalissimo.backend.tournaments.infrastructure.dto.web.TournamentDrawResponse;

/**
 * HTTP-операции организатора по подготовке жеребьёвки.
 */
@RestController
@PreAuthorize("hasAuthority('ROLE_ORGANIZER')")
public class TournamentDrawController {

    private static final String TOURNAMENT_ID = "tournamentId";
    private static final String DRAW_ID = "drawId";
    private static final String USER_ID_CLAIM = "claims['user_id']";

    private final TournamentDrawInPort draws;

    /**
     * Создаёт контроллер жеребьёвки.
     *
     * @param draws сценарии подготовки и утверждения
     */
    public TournamentDrawController(TournamentDrawInPort draws) {
        this.draws = draws;
    }

    /**
     * Запускает жеребьёвку или возвращает текущий результат при повторе.
     *
     * @param tournamentId идентификатор турнира
     * @param request параметры расчёта. Без тела или рейтингов корзины пропускаются
     * @param userId идентификатор организатора из JWT
     * @return 200 с корзинами или черновиком, 400 при ошибке запроса, 401 без JWT,
     *         403 при запрете, 404 без турнира или 409 при нехватке участников
     * @ignoreParams userId
     */
    @PostMapping("/api/v1/tournaments/{tournamentId}/draw")
    public TournamentDrawResponse start(
            @PathVariable(TOURNAMENT_ID) @Positive long tournamentId,
            @Valid @RequestBody(required = false) StartTournamentDrawRequest request,
            @AuthenticationPrincipal(expression = USER_ID_CLAIM) Number userId
    ) {
        return response(draws.start(userId.longValue(), tournamentId, ratings(request)));
    }

    /**
     * Заменяет текущий черновик жеребьёвки новой версией.
     *
     * @param tournamentId идентификатор турнира
     * @param drawId идентификатор текущей версии
     * @param request параметры расчёта. Без рейтингов корзины пропускаются
     * @param userId идентификатор организатора из JWT
     * @return 200 с новой версией, 400 при ошибке запроса, 401 без JWT, 403 при запрете,
     *         404 при отсутствии данных или 409 при устаревании либо подтверждении версии
     * @ignoreParams userId
     */
    @PostMapping("/api/v1/tournaments/{tournamentId}/draw/{drawId}/redraw")
    public TournamentDrawResponse redraw(
            @PathVariable(TOURNAMENT_ID) @Positive long tournamentId,
            @PathVariable(DRAW_ID) @Positive long drawId,
            @Valid @RequestBody(required = false) StartTournamentDrawRequest request,
            @AuthenticationPrincipal(expression = USER_ID_CLAIM) Number userId
    ) {
        return response(draws.redraw(userId.longValue(), tournamentId, drawId, ratings(request)));
    }

    /**
     * Возвращает последнюю подготовленную жеребьёвку владельцу турнира.
     *
     * @param tournamentId идентификатор турнира
     * @param userId идентификатор организатора из JWT
     * @return 200 с последним состоянием, 400 при ошибке параметров, 401 без JWT,
     *         403 при запрете или 404 при отсутствии турнира либо жеребьёвки
     * @ignoreParams userId
     */
    @GetMapping("/api/v1/tournaments/{tournamentId}/draw")
    public TournamentDrawResponse get(
            @PathVariable(TOURNAMENT_ID) @Positive long tournamentId,
            @AuthenticationPrincipal(expression = USER_ID_CLAIM) Number userId
    ) {
        return response(draws.get(userId.longValue(), tournamentId));
    }

    /**
     * Подтверждает показанные корзины и рассчитывает распределение команд.
     *
     * @param tournamentId идентификатор турнира
     * @param drawId идентификатор жеребьёвки
     * @param userId идентификатор организатора из JWT
     * @return 200 с распределением, 400 при ошибке параметров, 401 без JWT, 403 при запрете,
     *         404 при отсутствии данных или 409 при устаревании либо отсутствии корзин
     * @ignoreParams userId
     */
    @PutMapping("/api/v1/tournaments/{tournamentId}/draw/{drawId}/pots")
    public TournamentDrawResponse confirmPots(
            @PathVariable(TOURNAMENT_ID) @Positive long tournamentId,
            @PathVariable(DRAW_ID) @Positive long drawId,
            @AuthenticationPrincipal(expression = USER_ID_CLAIM) Number userId
    ) {
        return response(draws.confirmPots(userId.longValue(), tournamentId, drawId));
    }

    /**
     * Утверждает показанный черновик и возвращает сохранённый результат.
     *
     * @param tournamentId идентификатор турнира
     * @param drawId идентификатор черновика
     * @param userId идентификатор организатора из JWT
     * @return 200 с результатом, 400 при ошибке параметров, 401 без JWT, 403 при запрете,
     *         404 при отсутствии данных или 409 при устаревании либо неподтверждённых корзинах
     * @ignoreParams userId
     */
    @PutMapping("/api/v1/tournaments/{tournamentId}/draw/{drawId}/confirmation")
    public TournamentDrawResponse confirm(
            @PathVariable(TOURNAMENT_ID) @Positive long tournamentId,
            @PathVariable(DRAW_ID) @Positive long drawId,
            @AuthenticationPrincipal(expression = USER_ID_CLAIM) Number userId
    ) {
        return response(draws.confirm(userId.longValue(), tournamentId, drawId));
    }

    private static Map<Long, Integer> ratings(StartTournamentDrawRequest request) {
        return request == null || request.getRatings() == null ? Map.of() : request.getRatings();
    }

    private static TournamentDrawResponse response(DrawSnapshot result) {
        var layout = result.getLayout();
        var body = layout == null ? null : new TournamentDrawLayoutResponse(
                layout.getFormat(), layout.getSeedOrder(),
                layout.getCupSlots(), layout.getGroups());
        return new TournamentDrawResponse(
                result.getId(), result.getTournamentId(), result.getPhase(),
                result.getPots(), body);
    }
}
