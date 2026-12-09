package ru.goalissimo.backend.tournaments.infrastructure.dto.web;

import java.util.List;
import lombok.Data;

/**
 * Состояние состава команды.
 */
@Data
public final class TeamRosterResponse {

    /**
     * Сведения о команде.
     */
    private final TeamDetailsResponse team;

    /**
     * Футболисты команды.
     */
    private final List<TeamPlayerResponse> players;

    /**
     * Зарегистрированные футболисты вне состава этой команды.
     */
    private final List<TeamPlayerResponse> availablePlayers;
}
