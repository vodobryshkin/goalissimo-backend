package ru.goalissimo.backend.users.application.exception;

import java.io.Serial;

/**
 * Отклонение регистрации из-за занятого логина.
 */
public class UserNameAlreadyExist extends RuntimeException {

    private static final String MESSAGE = "Пользователь с таким логином уже существует";

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Создаёт исключение при обнаружении занятого логина.
     */
    public UserNameAlreadyExist() {
        this(null);
    }

    /**
     * Создаёт исключение при нарушении уникальности логина в хранилище.
     *
     * @param cause исходная ошибка хранилища
     */
    public UserNameAlreadyExist(Throwable cause) {
        super(MESSAGE, cause);
    }
}
