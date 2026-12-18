package ru.goalissimo.backend.matches.infrastructure.adapter.in;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import ru.goalissimo.backend.matches.application.dto.UpcomingMatch;
import ru.goalissimo.backend.matches.application.port.in.ListUpcomingMatchesInPort;
import ru.goalissimo.backend.matches.infrastructure.dto.web.UpcomingMatchPageResponse;
import ru.goalissimo.backend.matches.infrastructure.dto.web.UpcomingMatchReference;
import ru.goalissimo.backend.matches.infrastructure.dto.web.UpcomingMatchResponse;

/**
 * Ближайшие матчи.
 */
@RestController
public class UpcomingMatchController {

    private final ListUpcomingMatchesInPort matches;

    /**
     * Создаёт контроллер ближайших матчей.
     *
     * @param matches сценарий просмотра матчей
     */
    public UpcomingMatchController(ListUpcomingMatchesInPort matches) {
        this.matches = matches;
    }

    /**
     * Список ближайших матчей.
     *
     * @apiNote Возвращает опубликованные матчи всех турниров с текущего момента
     *     в порядке возрастания времени начала. Доступно с действительным JWT любой роли.
     *
     * @param query часть названия турнира или команды без учёта регистра.
     *     Пробельная строка не ограничивает список
     * @param page номер страницы с нуля, по умолчанию 0
     * @param size размер страницы от 1 до 100, по умолчанию 20
     * @return 200 со страницей, 400 при ошибке параметров или 401 без действительного JWT
     */
    @GetMapping(
            value = "/api/v1/matches/upcoming", produces = MediaType.APPLICATION_JSON_VALUE
    )
    public UpcomingMatchPageResponse list(
            @RequestParam(name = "query", required = false, defaultValue = "") String query,
            @RequestParam(name = "page", required = false, defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", required = false, defaultValue = "20") @Min(1) @Max(100)
            int size
    ) {
        if ((long) page * size > Integer.MAX_VALUE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "PAGE_OFFSET_TOO_LARGE");
        }
        var result = matches.list(query, page, size);
        return new UpcomingMatchPageResponse(
                result.items().stream().map(UpcomingMatchController::response).toList(),
                result.page(), result.size(), result.totalElements(), result.totalPages()
        );
    }

    private static UpcomingMatchResponse response(UpcomingMatch upcoming) {
        var match = upcoming.match();
        return new UpcomingMatchResponse(
                match.id(),
                new UpcomingMatchReference(match.tournamentId(), upcoming.tournamentTitle()),
                new UpcomingMatchReference(match.firstTeamId(), upcoming.firstTeamTitle()),
                new UpcomingMatchReference(match.secondTeamId(), upcoming.secondTeamTitle()),
                new UpcomingMatchReference(match.stadiumId(), upcoming.stadiumTitle()),
                match.start(),
                match.end()
        );
    }
}
