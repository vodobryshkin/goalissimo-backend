package ru.goalissimo.backend.tournaments.application.dto;

import lombok.Data;

/**
 * Краткие сведения о команде для каталога.
 */
@Data
public final class TeamSummary {

    /** Идентификатор команды. */
    private final long id;

    /** Название команды. */
    private final String title;

    /** Ссылка на логотип или null. */
    private final String logoLink;
}
