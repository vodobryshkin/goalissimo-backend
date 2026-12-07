package ru.goalissimo.backend.tournaments.application.exception;

import java.io.Serial;

/**
 * Отклонение заявки от пользователя без подтверждённой связи тренера с командой.
 */
public final class TournamentApplicationForbiddenException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Создаёт исключение для отказа в подаче заявки от имени команды.
     */
    public TournamentApplicationForbiddenException() {
        super("TEAM_APPLICATION_FORBIDDEN");
    }
}
