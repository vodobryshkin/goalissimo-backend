package ru.goalissimo.backend.tournaments.application.dto;

import lombok.Data;

/**
 * Данные для создания команды.
 */
@Data
public final class CreateTeamCommand {

    private final String title;
    private final String description;
    private final String logoLink;
}
