package ru.goalissimo.backend.tournaments.infrastructure.dto.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Запрос на создание команды.
 */
@Data
public final class CreateTeamRequest {

    /**
     * Название команды.
     */
    @NotBlank
    @Size(max = 255)
    private String title;

    /**
     * Описание команды.
     */
    @Size(max = 255)
    private String description;

    /**
     * Ссылка на логотип.
     */
    @Size(max = 255)
    private String logoLink;
}
