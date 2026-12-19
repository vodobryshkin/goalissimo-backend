package ru.goalissimo.backend.statistics.application.usecase;

import java.time.Clock;
import java.util.Optional;
import ru.goalissimo.backend.statistics.application.port.in.GetPlayerStatisticsInPort;
import ru.goalissimo.backend.statistics.application.port.out.FindPlayerStatisticsOutPort;
import ru.goalissimo.backend.statistics.domain.model.PlayerStatistics;

/** Возвращает статистику голов игрока на текущий момент. */
public final class GetPlayerStatisticsUseCase implements GetPlayerStatisticsInPort {

    private final FindPlayerStatisticsOutPort statistics;
    private final Clock clock;

    /**
     * Создаёт сценарий просмотра статистики игрока.
     *
     * @param statistics порт подсчёта голов
     * @param clock источник текущего времени
     */
    public GetPlayerStatisticsUseCase(FindPlayerStatisticsOutPort statistics, Clock clock) {
        this.statistics = statistics;
        this.clock = clock;
    }

    /** {@inheritDoc} */
    @Override
    public Optional<PlayerStatistics> get(long playerId) {
        return statistics.find(playerId, clock.instant());
    }
}
