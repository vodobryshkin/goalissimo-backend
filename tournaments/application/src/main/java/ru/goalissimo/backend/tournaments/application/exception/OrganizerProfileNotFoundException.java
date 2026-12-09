package ru.goalissimo.backend.tournaments.application.exception;

import java.io.Serial;

/**
 * Отклонение создания турнира при отсутствии профиля организатора.
 */
public class OrganizerProfileNotFoundException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Создаёт исключение для пользователя без профиля организатора.
     */
    public OrganizerProfileNotFoundException() {
        super("ORGANIZER_PROFILE_NOT_FOUND");
    }
}
