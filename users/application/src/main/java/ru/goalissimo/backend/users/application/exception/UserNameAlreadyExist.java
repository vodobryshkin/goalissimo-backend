package ru.goalissimo.backend.users.application.exception;

import java.io.Serial;

/**
 * Отклонение регистрации из-за занятого логина.
 */
public class UserNameAlreadyExist extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Создаёт исключение с причиной отказа.
     *
     * @param message описание конфликта
     */
    public UserNameAlreadyExist(String message) {
        super(message);
    }
}
