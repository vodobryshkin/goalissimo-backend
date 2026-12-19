package ru.goalissimo.backend.statistics.domain.model;

import java.math.BigDecimal;
import lombok.Data;

/** Сводная статистика команды по завершённым матчам с подтверждённым исходом. */
@Data
public final class TeamStatistics {

    /** Идентификатор команды. */
    private final long teamId;

    /** Количество сыгранных матчей с подтверждённым исходом. */
    private final long played;

    /** Количество побед, включая победы по пенальти. */
    private final long wins;

    /** Процент побед с округлением до двух знаков или null, если сыгранных матчей нет. */
    private final BigDecimal winPercent;
}
