package ru.goalissimo.backend.matches.infrastructure.adapter.in;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import ru.goalissimo.backend.matches.application.dto.MatchDetails;
import ru.goalissimo.backend.matches.application.dto.MatchPage;
import ru.goalissimo.backend.matches.application.port.in.ListUpcomingMatchesInPort;
import ru.goalissimo.backend.matches.application.port.in.ReadMatchCatalogInPort;
import ru.goalissimo.backend.matches.infrastructure.dto.web.MatchPageResponse;
import ru.goalissimo.backend.matches.infrastructure.dto.web.MatchReference;
import ru.goalissimo.backend.matches.infrastructure.dto.web.MatchResponse;

/**
 * Просмотр матчей.
 */
@RestController
public class MatchController {

    /**
     * Путь к списку ближайших матчей.
     */
    public static final String UPCOMING_PATH = "/api/v1/matches/upcoming";

    /**
     * Путь к списку завершённых матчей с подтверждённым счётом.
     */
    public static final String RESULTS_PATH = "/api/v1/matches/results";

    /**
     * Путь к списку завершённых матчей, ожидающих подтверждения счёта.
     */
    public static final String PENDING_RESULTS_PATH = "/api/v1/matches/pending-results";

    /**
     * Путь к карточке опубликованного матча.
     */
    public static final String MATCH_PATH = "/api/v1/matches/{matchId}";

    private final ListUpcomingMatchesInPort upcomingMatches;
    private final ReadMatchCatalogInPort matches;

    /**
     * Создаёт контроллер просмотра матчей.
     *
     * @param upcomingMatches сценарий просмотра ближайших матчей
     * @param matches сценарии просмотра результатов и карточек матчей
     */
    public MatchController(
            ListUpcomingMatchesInPort upcomingMatches, ReadMatchCatalogInPort matches
    ) {
        this.upcomingMatches = upcomingMatches;
        this.matches = matches;
    }

    /**
     * Список ближайших матчей.
     *
     * @apiNote Возвращает опубликованные матчи всех турниров, запланированные на текущий
     *     момент или позже. Фильтр по названию применяется до пагинации. Матчи отсортированы
     *     по времени начала, а при одинаковом времени — по идентификатору. Для доступа нужен
     *     действительный JWT. Подходит любая роль.
     *
     * @param query часть названия турнира или любой из двух команд без учёта регистра.
     *     Пробелы по краям удаляются. Пустое значение возвращает матчи без поиска
     * @param page номер страницы с нуля, по умолчанию 0
     * @param size размер страницы от 1 до 100, по умолчанию 20
     * @return 200 со страницей и общим количеством совпадений, 400 при неверном page,
     *     size или слишком большом смещении, 401 без действительного JWT
     */
    @GetMapping(value = UPCOMING_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
    public MatchPageResponse list(
            @RequestParam(name = "query", required = false, defaultValue = "") String query,
            @RequestParam(name = "page", required = false, defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", required = false, defaultValue = "20") @Min(1) @Max(100)
            int size
    ) {
        validateOffset(page, size);
        return pageResponse(upcomingMatches.list(query, page, size));
    }

    /**
     * Список результатов завершённых матчей.
     *
     * @apiNote Возвращает опубликованные матчи, время окончания которых уже наступило
     *     и счёт которых подтверждён. Поиск применяется до пагинации. Матчи отсортированы
     *     по времени окончания от новых к старым, при равном времени — по убыванию ID.
     *     Для доступа нужен действительный JWT любой роли.
     *
     * @param query часть названия турнира или любой из двух команд без учёта регистра.
     *     Пробелы по краям удаляются. Пустое значение возвращает результаты без поиска
     * @param page номер страницы с нуля, по умолчанию 0
     * @param size размер страницы от 1 до 100, по умолчанию 20
     * @return 200 со страницей результатов, 400 при неверном page, size или слишком большом
     *     смещении, 401 без действительного JWT
     */
    @GetMapping(value = RESULTS_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
    public MatchPageResponse listResults(
            @RequestParam(name = "query", required = false, defaultValue = "") String query,
            @RequestParam(name = "page", required = false, defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", required = false, defaultValue = "20") @Min(1) @Max(100)
            int size
    ) {
        validateOffset(page, size);
        return pageResponse(matches.listResults(query, page, size));
    }

    /**
     * Список завершённых матчей без подтверждённого счёта.
     *
     * @apiNote Организатор видит матчи своих турниров, судья видит матчи, на которые назначен.
     *     Для пользователя с обеими ролями список объединяет доступные матчи. Наличие событий
     *     на выдачу не влияет. Поиск и проверка доступа выполняются до пагинации. Порядок —
     *     по времени окончания от новых к старым, при равном времени — по убыванию ID.
     *
     * @param query часть названия турнира или любой из двух команд без учёта регистра.
     *     Пробелы по краям удаляются. Пустое значение возвращает матчи без поиска
     * @param page номер страницы с нуля, по умолчанию 0
     * @param size размер страницы от 1 до 100, по умолчанию 20
     * @param jwt проверенный токен пользователя
     * @return 200 со страницей доступных матчей, 400 при неверной пагинации,
     *     401 без действительного JWT, 403 без роли организатора или судьи
     * @ignoreParams jwt
     */
    @GetMapping(value = PENDING_RESULTS_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('ROLE_ORGANIZER', 'ROLE_REFEREE')")
    public MatchPageResponse listPendingResults(
            @RequestParam(name = "query", required = false, defaultValue = "") String query,
            @RequestParam(name = "page", required = false, defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", required = false, defaultValue = "20") @Min(1) @Max(100)
            int size,
            @AuthenticationPrincipal Jwt jwt
    ) {
        validateOffset(page, size);
        var editor = JwtMatchEditor.from(jwt);
        return pageResponse(matches.listPendingResults(editor, query, page, size));
    }

    /**
     * Карточка опубликованного матча.
     *
     * @apiNote Возвращает карточку матча по идентификатору независимо от времени начала.
     *     Поле refereeId содержит ID профиля судьи или null до назначения.
     *     Если матч завершился и итоговый счёт подтверждён, в карточке есть поле score.
     *     Для доступа нужен действительный JWT любой роли.
     *
     * @param matchId идентификатор опубликованного матча
     * @return 200 с карточкой, 400 при неверном идентификаторе, 401 без действительного JWT,
     *     404 если матч отсутствует
     */
    @GetMapping(value = MATCH_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
    public MatchResponse findById(@PathVariable("matchId") @Positive long matchId) {
        return matches.findById(matchId).map(MatchController::response)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "MATCH_NOT_FOUND"));
    }

    private static void validateOffset(int page, int size) {
        if ((long) page * size > Integer.MAX_VALUE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "PAGE_OFFSET_TOO_LARGE");
        }
    }

    private static MatchPageResponse pageResponse(MatchPage result) {
        return new MatchPageResponse(
                result.getItems().stream().map(MatchController::response).toList(),
                result.getPage(), result.getSize(), result.getTotalElements(),
                result.getTotalPages()
        );
    }

    private static MatchResponse response(MatchDetails details) {
        var match = details.getMatch();
        return new MatchResponse(
                match.getId(),
                new MatchReference(match.getTournamentId(), details.getTournamentTitle()),
                new MatchReference(match.getFirstTeamId(), details.getFirstTeamTitle()),
                new MatchReference(match.getSecondTeamId(), details.getSecondTeamTitle()),
                new MatchReference(match.getStadiumId(), details.getStadiumTitle()),
                match.getRefereeId(),
                match.getStart(),
                match.getEnd(),
                details.getScore()
        );
    }
}
