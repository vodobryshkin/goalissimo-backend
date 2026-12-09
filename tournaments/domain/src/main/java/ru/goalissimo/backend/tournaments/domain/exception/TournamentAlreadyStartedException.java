package ru.goalissimo.backend.tournaments.domain.exception;

import java.io.Serial;

/**
 * Отклонение изменения состава после наступления даты начала турнира.
 */
public final class TournamentAlreadyStartedException extends IllegalStateException {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Создаёт исключение для начавшегося турнира.
     */
    public TournamentAlreadyStartedException() {
        super("TOURNAMENT_ALREADY_STARTED");
    }
}
