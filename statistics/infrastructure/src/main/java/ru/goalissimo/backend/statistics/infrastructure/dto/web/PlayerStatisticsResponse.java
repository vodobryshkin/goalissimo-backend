package ru.goalissimo.backend.statistics.infrastructure.dto.web;

import lombok.Data;

/** Статистика голов игрока в HTTP-ответе. */
@Data
public final class PlayerStatisticsResponse {

    /** Идентификатор профиля игрока. */
    private final long playerId;

    /** Количество голов в завершённых матчах с подтверждённым счётом. */
    private final long goals;
}
