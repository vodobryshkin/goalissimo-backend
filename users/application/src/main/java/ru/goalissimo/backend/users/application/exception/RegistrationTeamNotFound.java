package ru.goalissimo.backend.users.application.exception;

import java.io.Serial;

/**
 * Отклонение регистрации тренера, если выбранная команда отсутствует.
 */
public class RegistrationTeamNotFound extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Создаёт исключение при отсутствии выбранной команды.
     *
     * @param cause исходная ошибка хранилища
     */
    public RegistrationTeamNotFound(Throwable cause) {
        super("TEAM_NOT_FOUND", cause);
    }
}
