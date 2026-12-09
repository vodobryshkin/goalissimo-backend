package ru.goalissimo.backend.tournaments.infrastructure.dto.web;

import lombok.Data;

/**
 * Место проведения матча.
 */
@Data
public final class ScheduledStadiumResponse {

    /**
     * Общий идентификатор стадиона.
     */
    private final long id;

    /**
     * Название поля или стадиона.
     */
    private final String title;

    /**
     * Город.
     */
    private final String city;

    /**
     * Адрес площадки.
     */
    private final String address;
}
