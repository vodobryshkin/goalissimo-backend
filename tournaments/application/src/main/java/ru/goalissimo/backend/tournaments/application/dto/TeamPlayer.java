package ru.goalissimo.backend.tournaments.application.dto;

import lombok.Data;

/**
 * Футболист с именем для отображения в списке команды.
 */
@Data
public final class TeamPlayer {

    private final long id;
    private final String displayName;
}
