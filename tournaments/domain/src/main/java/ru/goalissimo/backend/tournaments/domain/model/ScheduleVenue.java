package ru.goalissimo.backend.tournaments.domain.model;

import java.util.List;
import lombok.Getter;

/**
 * Доступность стадиона для размещения матчей конкретного турнира.
 */
@Getter
public final class ScheduleVenue {

    private final long stadiumId;
    private final List<StadiumWindow> windows;

    /**
     * Создаёт площадку с её сохранёнными окнами.
     *
     * @param stadiumId общий идентификатор стадиона
     * @param windows окна доступности турнира
     */
    public ScheduleVenue(long stadiumId, List<StadiumWindow> windows) {
        this.stadiumId = stadiumId;
        this.windows = List.copyOf(windows);
    }
}
