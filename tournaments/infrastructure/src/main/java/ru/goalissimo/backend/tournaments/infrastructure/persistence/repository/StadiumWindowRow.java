package ru.goalissimo.backend.tournaments.infrastructure.persistence.repository;

import java.time.Instant;
import java.time.Instant;

/**
 * Площадка с доступным интервалом, если он задан.
 */
public interface StadiumWindowRow {

    /**
     * Возвращает идентификатор стадиона.
     */
    long getStadiumId();

    /**
     * Возвращает название стадиона.
     */
    String getTitle();

    /**
     * Возвращает город.
     */
    String getCity();

    /**
     * Возвращает адрес.
     */
    String getAddress();

    /**
     * Возвращает вместимость.
     */
    Integer getCapacity();

    /**
     * Возвращает начало окна или null.
     */
    Instant getStartTime();

    /**
     * Возвращает конец окна или null.
     */
    Instant getEndTime();
}
