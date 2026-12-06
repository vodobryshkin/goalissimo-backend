package ru.goalissimo.backend.users.application.exception;

import java.io.Serial;

/**
 * Означает, что секрет обновления не подтверждает действующий сеанс.
 */
public class InvalidRefreshToken extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Создаёт общий отказ для недействительного секрета обновления.
     */
    public InvalidRefreshToken() {
        super("INVALID_REFRESH_TOKEN");
    }
}
