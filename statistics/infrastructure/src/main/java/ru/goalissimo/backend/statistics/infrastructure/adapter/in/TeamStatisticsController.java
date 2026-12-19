package ru.goalissimo.backend.statistics.infrastructure.adapter.in;

import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import ru.goalissimo.backend.statistics.application.port.in.GetTeamStatisticsInPort;
import ru.goalissimo.backend.statistics.domain.model.TeamStatistics;
import ru.goalissimo.backend.statistics.infrastructure.dto.web.TeamStatisticsResponse;

/** HTTP-операции просмотра статистики команд. */
@RestController
public class TeamStatisticsController {

    /** Путь к статистике команды. */
    public static final String TEAM_STATISTICS_PATH = "/api/v1/statistics/teams/{teamId}";

    private final GetTeamStatisticsInPort statistics;

    /**
     * Создаёт контроллер статистики команд.
     *
     * @param statistics сценарий просмотра статистики
     */
    public TeamStatisticsController(GetTeamStatisticsInPort statistics) {
        this.statistics = statistics;
    }

    /**
     * Возвращает статистику конкретной команды.
     *
     * @apiNote Для доступа нужен действительный JWT любой роли. Учитываются завершённые
     *     матчи с подтверждённым исходом. Победы по пенальти входят в число побед.
     *     Если сыгранных матчей нет, played и wins равны 0, а winPercent равен null.
     *
     * @param teamId положительный идентификатор команды
     * @return 200 со статистикой, 400 при некорректном teamId, 401 без действительного JWT
     *     и 404, если команда не найдена
     */
    @GetMapping(value = TEAM_STATISTICS_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
    public TeamStatisticsResponse get(@PathVariable("teamId") @Positive long teamId) {
        TeamStatistics result = statistics.get(teamId)
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "TEAM_NOT_FOUND"));
        return new TeamStatisticsResponse(
                result.getTeamId(), result.getPlayed(), result.getWins(), result.getWinPercent());
    }
}
