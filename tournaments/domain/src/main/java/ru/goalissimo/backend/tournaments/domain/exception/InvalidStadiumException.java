package ru.goalissimo.backend.tournaments.domain.exception;

import java.io.Serial;

/**
 * Отклоняет некорректные сведения о стадионе или его доступности.
 */
public final class InvalidStadiumException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Создаёт исключение с причиной отказа.
     *
     * @param code код ошибки данных стадиона
     */
    public InvalidStadiumException(String code) {
        super(code);
    }
}
