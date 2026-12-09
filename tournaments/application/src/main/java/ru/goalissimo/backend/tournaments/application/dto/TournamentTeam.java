package ru.goalissimo.backend.tournaments.application.dto;

import lombok.Data;

/**
 * Данные команды для выбора участников турнира.
 */
@Data
public final class TournamentTeam {

    private final long id;
    private final String title;
}
