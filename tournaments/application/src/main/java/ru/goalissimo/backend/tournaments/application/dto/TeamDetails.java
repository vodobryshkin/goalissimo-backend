package ru.goalissimo.backend.tournaments.application.dto;

import lombok.Data;

/**
 * Основные сведения о команде.
 */
@Data
public final class TeamDetails {

    private final long id;
    private final String title;
    private final String description;
    private final String logoLink;
}
