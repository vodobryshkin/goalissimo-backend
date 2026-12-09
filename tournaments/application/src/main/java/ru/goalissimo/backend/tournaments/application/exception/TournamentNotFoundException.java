package ru.goalissimo.backend.tournaments.application.exception;

import java.io.Serial;

/**
 * Отклонение операции для отсутствующего турнира.
 */
public final class TournamentNotFoundException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Создаёт исключение для отсутствующего турнира.
     */
    public TournamentNotFoundException() {
        super("TOURNAMENT_NOT_FOUND");
    }
}
