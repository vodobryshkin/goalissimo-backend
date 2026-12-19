package ru.goalissimo.backend.tournaments.infrastructure.persistence.repository;

import java.time.Instant;
import java.time.Instant;

/**
 * Размещение матча в расписании.
 */
public interface PlacementRow {

    /**
     * Возвращает идентификатор первой команды.
     */
    long getFirstTeamId();

    /**
     * Возвращает идентификатор второй команды.
     */
    long getSecondTeamId();

    /**
     * Возвращает идентификатор стадиона.
     */
    long getStadiumId();

    /**
     * Возвращает время начала.
     */
    Instant getStartTime();

    /**
     * Возвращает время окончания.
     */
    Instant getEndTime();
}
