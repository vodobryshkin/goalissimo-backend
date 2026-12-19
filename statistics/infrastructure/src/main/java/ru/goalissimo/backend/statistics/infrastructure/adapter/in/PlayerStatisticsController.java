package ru.goalissimo.backend.statistics.infrastructure.adapter.in;

import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import ru.goalissimo.backend.statistics.application.port.in.GetPlayerStatisticsInPort;
import ru.goalissimo.backend.statistics.domain.model.PlayerStatistics;
import ru.goalissimo.backend.statistics.infrastructure.dto.web.PlayerStatisticsResponse;

/** HTTP-операции просмотра статистики игроков. */
@RestController
public class PlayerStatisticsController {

    /** Путь к статистике игрока. */
    public static final String PLAYER_STATISTICS_PATH = "/api/v1/statistics/players/{playerId}";

    private final GetPlayerStatisticsInPort statistics;

    /**
     * Создаёт контроллер статистики игроков.
     *
     * @param statistics сценарий просмотра статистики
     */
    public PlayerStatisticsController(GetPlayerStatisticsInPort statistics) {
        this.statistics = statistics;
    }

    /**
     * Возвращает количество голов конкретного игрока.
     *
     * @apiNote Для доступа нужен действительный JWT любой роли. Учитываются голы
     *     в завершённых матчах с подтверждённым счётом. Автоголы не учитываются.
     *     Если у игрока нет таких голов, goals равен 0.
     *
     * @param playerId положительный идентификатор профиля игрока
     * @return 200 со статистикой, 400 при некорректном playerId, 401 без действительного JWT
     *     и 404, если игрок не найден
     */
    @GetMapping(value = PLAYER_STATISTICS_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
    public PlayerStatisticsResponse get(@PathVariable("playerId") @Positive long playerId) {
        PlayerStatistics result = statistics.get(playerId)
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "PLAYER_NOT_FOUND"));
        return new PlayerStatisticsResponse(result.getPlayerId(), result.getGoals());
    }
}
