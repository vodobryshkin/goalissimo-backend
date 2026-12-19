package ru.goalissimo.backend.statistics.application.port.out;

import java.time.Instant;
import java.util.Optional;
import ru.goalissimo.backend.statistics.domain.model.PlayerStatistics;

/** Выходной порт подсчёта голов игрока. */
@FunctionalInterface
public interface FindPlayerStatisticsOutPort {

    /**
     * Подсчитывает голы в завершённых матчах с подтверждённым счётом.
     *
     * @param playerId идентификатор профиля
     * @param endedBy момент, к которому матч должен завершиться
     * @return статистика либо пустой результат, если профиль отсутствует
     */
    Optional<PlayerStatistics> find(long playerId, Instant endedBy);
}
