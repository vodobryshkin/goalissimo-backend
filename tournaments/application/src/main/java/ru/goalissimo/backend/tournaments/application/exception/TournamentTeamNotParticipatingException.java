package ru.goalissimo.backend.tournaments.application.exception;

import java.io.Serial;

/**
 * Отклонение удаления команды, которая не участвует в выбранном турнире.
 */
public final class TournamentTeamNotParticipatingException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Создаёт исключение при отсутствии команды в составе турнира.
     */
    public TournamentTeamNotParticipatingException() {
        super("TEAM_NOT_IN_TOURNAMENT");
    }
}
