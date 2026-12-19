package ru.goalissimo.backend.statistics.application.port.in;

import java.util.Optional;
import ru.goalissimo.backend.statistics.domain.model.TeamStatistics;

/** Входной порт просмотра статистики команды. */
@FunctionalInterface
public interface GetTeamStatisticsInPort {

    /**
     * Возвращает статистику по завершённым матчам команды.
     *
     * @param teamId идентификатор команды
     * @return статистика команды или пустой результат, если команда не найдена
     */
    Optional<TeamStatistics> get(long teamId);
}
