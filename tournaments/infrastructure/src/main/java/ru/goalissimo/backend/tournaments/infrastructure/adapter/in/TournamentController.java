package ru.goalissimo.backend.tournaments.infrastructure.adapter.in;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import ru.goalissimo.backend.tournaments.application.dto.CreateTournamentCommand;
import ru.goalissimo.backend.tournaments.application.dto.MyTournamentPage;
import ru.goalissimo.backend.tournaments.application.dto.TournamentPage;
import ru.goalissimo.backend.tournaments.application.port.in.CreateTournamentInPort;
import ru.goalissimo.backend.tournaments.application.port.in.ListMyTournamentsInPort;
import ru.goalissimo.backend.tournaments.application.port.in.ListTournamentsInPort;
import ru.goalissimo.backend.tournaments.infrastructure.dto.web.CreateTournamentRequest;
import ru.goalissimo.backend.tournaments.infrastructure.dto.web.CreateTournamentResponse;

/**
 * HTTP-операции с футбольными турнирами.
 */
@RestController
public class TournamentController {

    /** Путь создания турнира и просмотра общего каталога. */
    public static final String TOURNAMENTS_PATH = "/api/v1/tournaments";

    /** Путь к турнирам текущего пользователя. */
    public static final String MY_TOURNAMENTS_PATH = "/api/v1/tournaments/mine";

    private static final String USER_ID_CLAIM = "claims['user_id']";

    private final CreateTournamentInPort tournaments;
    private final ListMyTournamentsInPort myTournaments;
    private final ListTournamentsInPort catalog;

    /**
     * Создаёт контроллер турниров.
     *
     * @param tournaments сценарий создания турнира
     * @param myTournaments сценарий просмотра турниров пользователя
     * @param catalog сценарий просмотра общего каталога
     */
    public TournamentController(
            CreateTournamentInPort tournaments, ListMyTournamentsInPort myTournaments,
            ListTournamentsInPort catalog
    ) {
        this.tournaments = tournaments;
        this.myTournaments = myTournaments;
        this.catalog = catalog;
    }

    /**
     * Создаёт футбольный турнир от имени текущего организатора.
     *
     * @param request параметры нового турнира
     * @param userId идентификатор пользователя из проверенного JWT
     * @return 201 с идентификатором и параметрами турнира, 400 при некорректных данных,
     *         401 при недействительном JWT или 403 при отсутствии роли или профиля организатора
     * @ignoreParams userId
     */
    @PostMapping(TOURNAMENTS_PATH)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('ROLE_ORGANIZER')")
    public CreateTournamentResponse create(
            @Valid @RequestBody CreateTournamentRequest request,
            @AuthenticationPrincipal(expression = USER_ID_CLAIM) Number userId
    ) {
        var command = new CreateTournamentCommand(
                request.getTitle(), request.getDescription(), request.getPlayersPerTeam(),
                request.getPlannedTeamCount(), request.getFormat(), request.getGroupCount(),
                request.getStartDate());
        var created = tournaments.create(userId.longValue(), command);
        var tournament = created.getTournament();
        return new CreateTournamentResponse(
                created.getId(), tournament.getTitle(), tournament.getDescription(),
                tournament.getPlayersPerTeam(), tournament.getPlannedTeamCount(),
                tournament.getFormat(), tournament.getGroupCount(), tournament.getStartDate());
    }

    /**
     * Возвращает страницу общего каталога турниров.
     *
     * @apiNote Доступно с действительным JWT при любой роли. В каталог входят турниры всех
     *     организаторов, в том числе без опубликованного расписания. Сортировка по убыванию
     *     даты начала и идентификатора. Турниры без даты идут последними.
     *     Для страницы за пределами каталога массив items пустой.
     * @param page номер страницы с нуля, по умолчанию 0
     * @param size размер страницы от 1 до 100, по умолчанию 20
     * @return 200 со страницей турниров, 400 при некорректной пагинации или 401 без JWT
     */
    @GetMapping(TOURNAMENTS_PATH)
    public TournamentPage list(
            @RequestParam(name = "page", required = false, defaultValue = "0") int page,
            @RequestParam(name = "size", required = false, defaultValue = "20") @Positive @Max(100)
            int size
    ) {
        validatePagination(page, size);
        return catalog.list(page, size);
    }

    /**
     * Возвращает страницу турниров текущего пользователя.
     *
     * @apiNote Для игрока учитываются утверждённые составы турниров, для тренера — участие
     *     его подтверждённых команд, для организатора — владение турниром, для судьи — назначение
     *     на матч. Связи объединяются до пагинации. Турниры без расписания тоже включаются,
     *     если связь уже существует. Сортировка по убыванию даты начала и идентификатора.
     *     Турниры без даты идут последними.
     * @param userId идентификатор пользователя из проверенного JWT
     * @param page номер страницы с нуля, по умолчанию 0
     * @param size размер страницы от 1 до 100, по умолчанию 20
     * @return 200 со страницей турниров, 400 при ошибке пагинации или 401 без JWT
     * @ignoreParams userId
     */
    @GetMapping(MY_TOURNAMENTS_PATH)
    public MyTournamentPage listMine(
            @AuthenticationPrincipal(expression = USER_ID_CLAIM) Number userId,
            @RequestParam(name = "page", required = false, defaultValue = "0") int page,
            @RequestParam(name = "size", required = false, defaultValue = "20") @Positive @Max(100)
            int size
    ) {
        validatePagination(page, size);
        return myTournaments.list(userId.longValue(), page, size);
    }

    private void validatePagination(int page, int size) {
        if (page < 0 || (long) page * size > Integer.MAX_VALUE) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "INVALID_TOURNAMENT_PAGINATION");
        }
    }
}
