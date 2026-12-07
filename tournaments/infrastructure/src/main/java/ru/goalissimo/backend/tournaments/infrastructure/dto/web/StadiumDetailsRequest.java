package ru.goalissimo.backend.tournaments.infrastructure.dto.web;

import lombok.Data;

/**
 * Реквизиты площадки. Вместимость может отсутствовать.
 */
@Data
public class StadiumDetailsRequest {

    /**
     * Название стадиона.
     */
    private String title;

    /**
     * Город, в котором находится стадион.
     */
    private String city;

    /**
     * Адрес стадиона в городе.
     */
    private String address;

    /**
     * Неотрицательная вместимость.
     */
    private Integer capacity;
}
