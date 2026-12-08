package ru.goalissimo.backend.users.application.exception;

import java.io.Serial;

/**
 * Отказ во входе при неподтверждённых учётных данных.
 */
public class InvalidLoginCredentials extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Создаёт одинаковую ошибку для неизвестного логина и неверного пароля.
     */
    public InvalidLoginCredentials() {
        super("INVALID_CREDENTIALS");
    }
}
