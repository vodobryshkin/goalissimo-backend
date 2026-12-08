package ru.goalissimo.backend.users.application.exception;

import java.io.Serial;

/**
 * Отклонение регистрации из-за занятого адреса электронной почты.
 */
public class UserEmailAlreadyExists extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Создаёт исключение при нарушении уникальности адреса.
     *
     * @param cause исходная ошибка хранилища
     */
    public UserEmailAlreadyExists(Throwable cause) {
        super("EMAIL_ALREADY_EXISTS", cause);
    }
}
