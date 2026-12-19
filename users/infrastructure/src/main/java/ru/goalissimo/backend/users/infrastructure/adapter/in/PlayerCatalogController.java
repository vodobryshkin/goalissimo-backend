package ru.goalissimo.backend.users.infrastructure.adapter.in;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import ru.goalissimo.backend.users.application.dto.PlayerPage;
import ru.goalissimo.backend.users.application.port.in.ListPlayersInPort;

/** HTTP-операции просмотра каталога игроков. */
@RestController
public class PlayerCatalogController {

    /** Путь к каталогу игроков. */
    public static final String PLAYERS_PATH = "/api/v1/players";

    private final ListPlayersInPort catalog;

    /**
     * Создаёт контроллер каталога игроков.
     *
     * @param catalog сценарий просмотра каталога
     */
    public PlayerCatalogController(ListPlayersInPort catalog) {
        this.catalog = catalog;
    }

    /**
     * Возвращает страницу игроков.
     *
     * @apiNote В каталог входят учётные записи с ролью ROLE_PLAYER и профилем игрока.
     *     Поиск выполняется до пагинации. Игроки сортируются по отображаемому имени
     *     без учёта регистра, затем по идентификатору профиля. Для доступа нужен
     *     действительный JWT любой роли.
     *
     * @param query часть отображаемого имени игрока или названия его команды без учёта регистра.
     *     Пробелы по краям удаляются. Пустое значение возвращает список без поиска
     * @param page номер страницы с нуля, по умолчанию 0
     * @param size размер страницы от 1 до 100, по умолчанию 20
     * @return 200 со страницей игроков, 400 при некорректной пагинации
     *     и 401 без действительного JWT
     */
    @GetMapping(PLAYERS_PATH)
    public PlayerPage list(
            @RequestParam(name = "query", required = false, defaultValue = "") String query,
            @RequestParam(name = "page", required = false, defaultValue = "0") int page,
            @RequestParam(name = "size", required = false, defaultValue = "20") @Positive @Max(100)
            int size
    ) {
        if (page < 0 || (long) page * size > Integer.MAX_VALUE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "INVALID_PLAYER_PAGINATION");
        }
        return catalog.list(query, page, size);
    }
}
