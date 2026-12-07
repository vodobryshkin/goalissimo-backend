package ru.goalissimo.backend.tournaments.infrastructure.dto.web;

import lombok.Data;

/**
 * Основные сведения о команде в HTTP-ответе.
 */
@Data
public final class TeamDetailsResponse {

    /**
     * Идентификатор команды.
     */
    private final long id;

    /**
     * Название команды.
     */
    private final String title;

    /**
     * Описание команды.
     */
    private final String description;

    /**
     * Ссылка на логотип.
     */
    private final String logoLink;
}
