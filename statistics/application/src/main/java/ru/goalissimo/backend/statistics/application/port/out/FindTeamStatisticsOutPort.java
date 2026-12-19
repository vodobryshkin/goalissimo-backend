package ru.goalissimo.backend.statistics.application.port.out;

import java.time.Instant;
import java.util.Optional;
import ru.goalissimo.backend.statistics.domain.model.TeamStatistics;

/** Выходной порт чтения статистики команды. */
@FunctionalInterface
public interface FindTeamStatisticsOutPort {

    /**
     * Считает статистику команды по завершённым матчам с подтверждённым исходом.
     *
     * @param teamId идентификатор команды
     * @param endedBy предельное время окончания матча
     * @return статистика команды или пустой результат, если команда не найдена
     */
    Optional<TeamStatistics> find(long teamId, Instant endedBy);
}
