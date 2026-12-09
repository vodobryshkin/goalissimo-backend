package ru.goalissimo.backend.tournaments.infrastructure.dto.web;

import java.util.List;
import lombok.Data;

/**
 * Реквизиты стадиона и окна его доступности для запрошенного турнира.
 */
@Data
public final class TournamentStadiumResponse {

    /**
     * Общий идентификатор стадиона.
     */
    private final long stadiumId;

    /**
     * Название стадиона.
     */
    private final String title;

    /**
     * Город, в котором находится стадион.
     */
    private final String city;

    /**
     * Адрес стадиона в городе.
     */
    private final String address;

    /**
     * Неотрицательная вместимость или пустое значение.
     */
    private final Integer capacity;

    /**
     * Окна турнира в порядке начала и окончания.
     */
    private final List<StadiumWindowResponse> windows;
}
