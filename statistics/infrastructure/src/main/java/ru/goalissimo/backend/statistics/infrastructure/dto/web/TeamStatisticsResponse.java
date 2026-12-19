package ru.goalissimo.backend.statistics.infrastructure.dto.web;

import java.math.BigDecimal;
import lombok.Data;

/** Статистика команды в HTTP-ответе. */
@Data
public final class TeamStatisticsResponse {

    /** Идентификатор команды. */
    private final long teamId;

    /** Количество сыгранных матчей с подтверждённым исходом. */
    private final long played;

    /** Количество побед, включая победы по пенальти. */
    private final long wins;

    /** Процент побед с округлением до двух знаков или null, если сыгранных матчей нет. */
    private final BigDecimal winPercent;
}
