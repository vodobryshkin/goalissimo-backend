package ru.goalissimo.backend.tournaments.infrastructure.dto.web;

import lombok.Data;

/**
 * Команда в списке участников или доступных команд.
 */
@Data
public final class TournamentTeamResponse {

    /**
     * Идентификатор команды.
     */
    private final long id;

    /**
     * Название команды.
     */
    private final String title;
}
