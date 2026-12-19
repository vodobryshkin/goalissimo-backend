package ru.goalissimo.backend.statistics.application.port.in;

import java.util.Optional;
import ru.goalissimo.backend.statistics.domain.model.PlayerStatistics;

/** Входной порт просмотра статистики игрока. */
@FunctionalInterface
public interface GetPlayerStatisticsInPort {

    /**
     * Возвращает статистику по идентификатору профиля игрока.
     *
     * @param playerId идентификатор профиля
     * @return статистика либо пустой результат, если профиль отсутствует
     */
    Optional<PlayerStatistics> get(long playerId);
}
