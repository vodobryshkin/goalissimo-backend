package ru.goalissimo.backend.statistics.application.usecase;

import java.time.Clock;
import java.util.Optional;
import ru.goalissimo.backend.statistics.application.port.in.GetTeamStatisticsInPort;
import ru.goalissimo.backend.statistics.application.port.out.FindTeamStatisticsOutPort;
import ru.goalissimo.backend.statistics.domain.model.TeamStatistics;

/** Читает статистику команды на момент запроса. */
public final class GetTeamStatisticsUseCase implements GetTeamStatisticsInPort {

    private final FindTeamStatisticsOutPort statistics;
    private final Clock clock;

    /**
     * Создаёт сценарий просмотра статистики команды.
     *
     * @param statistics порт расчёта статистики
     * @param clock источник текущего времени
     */
    public GetTeamStatisticsUseCase(FindTeamStatisticsOutPort statistics, Clock clock) {
        this.statistics = statistics;
        this.clock = clock;
    }

    /** {@inheritDoc} */
    @Override
    public Optional<TeamStatistics> get(long teamId) {
        return statistics.find(teamId, clock.instant());
    }
}
