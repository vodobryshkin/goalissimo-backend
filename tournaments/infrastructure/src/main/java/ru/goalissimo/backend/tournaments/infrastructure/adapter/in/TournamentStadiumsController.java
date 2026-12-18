package ru.goalissimo.backend.tournaments.infrastructure.adapter.in;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.time.Instant;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.goalissimo.backend.tournaments.application.dto.CreateTournamentStadiumCommand;
import ru.goalissimo.backend.tournaments.application.dto.TournamentStadium;
import ru.goalissimo.backend.tournaments.application.port.in.TournamentStadiumsInPort;
import ru.goalissimo.backend.tournaments.domain.model.StadiumDetails;
import ru.goalissimo.backend.tournaments.domain.model.StadiumWindow;
import ru.goalissimo.backend.tournaments.infrastructure.dto.web.CreateTournamentStadiumRequest;
import ru.goalissimo.backend.tournaments.infrastructure.dto.web.StadiumDetailsRequest;
import ru.goalissimo.backend.tournaments.infrastructure.dto.web.StadiumWindowRequest;
import ru.goalissimo.backend.tournaments.infrastructure.dto.web.StadiumWindowResponse;
import ru.goalissimo.backend.tournaments.infrastructure.dto.web.TournamentStadiumResponse;

/**
 * Управляет стадионами и их доступностью для турнира организатора.
 */
@RestController
@RequestMapping("/api/v1/tournaments/{tournamentId}/stadiums")
@PreAuthorize("hasAuthority('ROLE_ORGANIZER')")
public class TournamentStadiumsController {

    private static final String TOURNAMENT_ID = "tournamentId";
    private static final String STADIUM_ID = "stadiumId";
    private static final String USER_ID_CLAIM = "claims['user_id']";

    private final TournamentStadiumsInPort stadiums;

    /**
     * Создаёт контроллер стадионов турнира.
     *
     * @param stadiums сценарии управления доступностью площадок
     */
    public TournamentStadiumsController(TournamentStadiumsInPort stadiums) {
        this.stadiums = stadiums;
    }

    /**
     * Привязывает стадион и сохраняет его начальные окна атомарно.
     *
     * @param tournamentId идентификатор турнира
     * @param request реквизиты стадиона и начальная доступность
     * @param userId идентификатор организатора из JWT
     * @return 200 с привязанным стадионом, 400 при ошибке данных, 401 без JWT,
     *         403 при запрете или 404 при отсутствии турнира
     * @ignoreParams userId
     */
    @PostMapping
    public TournamentStadiumResponse attach(
            @PathVariable(TOURNAMENT_ID) @Positive long tournamentId,
            @Valid @RequestBody CreateTournamentStadiumRequest request,
            @AuthenticationPrincipal(expression = USER_ID_CLAIM) Number userId
    ) {
        List<StadiumWindow> windows = request.getWindows() == null ? List.of()
                : request.getWindows().stream().map(TournamentStadiumsController::window).toList();
        var command = new CreateTournamentStadiumCommand(details(request), windows);
        return response(stadiums.create(userId.longValue(), tournamentId, command));
    }

    /**
     * Возвращает стадионы турнира и сохранённую доступность.
     *
     * @param tournamentId идентификатор турнира
     * @param userId идентификатор организатора из JWT
     * @return 200 со списком, 400 при ошибке параметра, 401 без JWT,
     *         403 при запрете или 404 при отсутствии турнира
     * @ignoreParams userId
     */
    @GetMapping
    public List<TournamentStadiumResponse> list(
            @PathVariable(TOURNAMENT_ID) @Positive long tournamentId,
            @AuthenticationPrincipal(expression = USER_ID_CLAIM) Number userId
    ) {
        return stadiums.list(userId.longValue(), tournamentId).stream()
                .map(TournamentStadiumsController::response).toList();
    }

    /**
     * Добавляет окно к сохранённой доступности стадиона.
     *
     * @param tournamentId идентификатор турнира
     * @param stadiumId идентификатор стадиона
     * @param request начало и окончание окна
     * @param userId идентификатор организатора из JWT
     * @return 200 со всеми окнами стадиона, 400 при ошибке данных, 401 без JWT,
     *         403 при запрете или 404 при отсутствии турнира либо привязки
     * @ignoreParams userId
     */
    @PostMapping("/{stadiumId}/windows")
    public TournamentStadiumResponse addWindow(
            @PathVariable(TOURNAMENT_ID) @Positive long tournamentId,
            @PathVariable(STADIUM_ID) @Positive long stadiumId,
            @Valid @RequestBody StadiumWindowRequest request,
            @AuthenticationPrincipal(expression = USER_ID_CLAIM) Number userId
    ) {
        return response(stadiums.addWindow(userId.longValue(), tournamentId, stadiumId,
                window(request)));
    }

    /**
     * Обновляет реквизиты стадиона с сохранением текущих окон.
     *
     * @param tournamentId идентификатор турнира
     * @param stadiumId идентификатор стадиона
     * @param request новые реквизиты
     * @param userId идентификатор организатора из JWT
     * @return 200 с обновлёнными данными, 400 при ошибке данных, 401 без JWT,
     *         403 при запрете, 404 при отсутствии турнира либо привязки
     *         или 409 при совпадении реквизитов с другой площадкой
     * @ignoreParams userId
     */
    @PutMapping("/{stadiumId}")
    public TournamentStadiumResponse update(
            @PathVariable(TOURNAMENT_ID) @Positive long tournamentId,
            @PathVariable(STADIUM_ID) @Positive long stadiumId,
            @Valid @RequestBody StadiumDetailsRequest request,
            @AuthenticationPrincipal(expression = USER_ID_CLAIM) Number userId
    ) {
        return response(stadiums.update(userId.longValue(), tournamentId, stadiumId,
                details(request)));
    }

    /**
     * Заменяет обе границы выбранного окна. Точное совпадение с другим окном сохраняет
     * один интервал.
     *
     * @param tournamentId идентификатор турнира
     * @param stadiumId идентификатор стадиона
     * @param originalStart сохранённое начало окна с часовым сдвигом
     * @param originalEnd сохранённое окончание окна с часовым сдвигом
     * @param request новые границы окна
     * @param userId идентификатор владельца из JWT
     * @return 200 со стадионом и текущими окнами, 400 при ошибке параметров, 401 без JWT,
     *         403 при запрете, 404 при отсутствии турнира или окна, 409 с matchId при потере
     *         покрытия опубликованного матча
     * @ignoreParams userId
     */
    @PutMapping("/{stadiumId}/windows/{originalStart}/{originalEnd}")
    public TournamentStadiumResponse replaceWindow(
            @PathVariable(TOURNAMENT_ID) @Positive long tournamentId,
            @PathVariable(STADIUM_ID) @Positive long stadiumId,
            @PathVariable("originalStart") Instant originalStart,
            @PathVariable("originalEnd") Instant originalEnd,
            @Valid @RequestBody StadiumWindowRequest request,
            @AuthenticationPrincipal(expression = USER_ID_CLAIM) Number userId
    ) {
        var original = new StadiumWindow(originalStart, originalEnd);
        return response(stadiums.changeWindow(userId.longValue(), tournamentId, stadiumId,
                original, window(request)));
    }

    /**
     * Удаляет выбранное окно стадиона.
     *
     * @param tournamentId идентификатор турнира
     * @param stadiumId идентификатор стадиона
     * @param originalStart сохранённое начало окна с часовым сдвигом
     * @param originalEnd сохранённое окончание окна с часовым сдвигом
     * @param userId идентификатор владельца из JWT
     * @return 200 со стадионом и текущими окнами, 400 при ошибке параметров, 401 без JWT,
     *         403 при запрете, 404 при отсутствии турнира или окна, 409 с matchId при потере
     *         покрытия опубликованного матча
     * @ignoreParams userId
     */
    @DeleteMapping("/{stadiumId}/windows/{originalStart}/{originalEnd}")
    public TournamentStadiumResponse removeWindow(
            @PathVariable(TOURNAMENT_ID) @Positive long tournamentId,
            @PathVariable(STADIUM_ID) @Positive long stadiumId,
            @PathVariable("originalStart") Instant originalStart,
            @PathVariable("originalEnd") Instant originalEnd,
            @AuthenticationPrincipal(expression = USER_ID_CLAIM) Number userId
    ) {
        var original = new StadiumWindow(originalStart, originalEnd);
        return response(stadiums.changeWindow(userId.longValue(), tournamentId, stadiumId,
                original, null));
    }

    private static StadiumDetails details(StadiumDetailsRequest request) {
        return new StadiumDetails(request.getTitle(), request.getCity(), request.getAddress(),
                request.getCapacity());
    }

    private static StadiumWindow window(StadiumWindowRequest request) {
        return new StadiumWindow(request.getStart().toInstant(), request.getEnd().toInstant());
    }

    private static TournamentStadiumResponse response(TournamentStadium stadium) {
        var details = stadium.getDetails();
        var windows = stadium.getWindows().stream()
                .map(value -> new StadiumWindowResponse(value.getStart(), value.getEnd()))
                .toList();
        return new TournamentStadiumResponse(stadium.getStadiumId(), details.getTitle(),
                details.getCity(), details.getAddress(), details.getCapacity(), windows);
    }
}
