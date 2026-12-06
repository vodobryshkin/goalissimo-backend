package ru.goalissimo.backend.tournaments.domain.exception;

import java.io.Serial;

/**
 * Отклонение доступа к операциям организатора другого турнира.
 */
public final class TournamentOrganizerMismatchException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Создаёт исключение при несовпадении организатора турнира.
     */
    public TournamentOrganizerMismatchException() {
        super("TOURNAMENT_ORGANIZER_MISMATCH");
    }
}
