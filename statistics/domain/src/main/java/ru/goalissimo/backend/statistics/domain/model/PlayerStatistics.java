package ru.goalissimo.backend.statistics.domain.model;

import lombok.Data;

/** Сводная статистика голов игрока. */
@Data
public final class PlayerStatistics {

    /** Идентификатор профиля игрока. */
    private final long playerId;

    /** Количество голов в завершённых матчах с подтверждённым счётом. */
    private final long goals;
}
