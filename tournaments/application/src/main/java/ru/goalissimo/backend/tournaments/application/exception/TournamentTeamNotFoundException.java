package ru.goalissimo.backend.tournaments.application.exception;

import java.io.Serial;

/**
 * Отклонение добавления отсутствующей команды в турнир.
 */
public final class TournamentTeamNotFoundException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Создаёт исключение для отсутствующей команды.
     */
    public TournamentTeamNotFoundException() {
        super("TEAM_NOT_FOUND");
    }
}
