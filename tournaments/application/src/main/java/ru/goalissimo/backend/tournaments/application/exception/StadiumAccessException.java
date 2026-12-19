package ru.goalissimo.backend.tournaments.application.exception;

import java.io.Serial;
import lombok.Getter;

/**
 * Отклоняет операцию из-за отсутствия привязки, права или уникальности стадиона.
 */
@Getter
public final class StadiumAccessException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    private final Reason reason;

    /**
     * Создаёт исключение с причиной отказа операции со стадионом.
     *
     * @param reason причина отказа
     */
    public StadiumAccessException(Reason reason) {
        this(reason, null);
    }

    /**
     * Создаёт исключение с причиной отказа и исходной ошибкой.
     *
     * @param reason причина отказа
     * @param cause исходная ошибка
     */
    public StadiumAccessException(Reason reason, Throwable cause) {
        super(reason.name(), cause);
        this.reason = reason;
    }

    /**
     * Причины отказа операции с площадкой турнира.
     */
    public enum Reason {

        /**
         * Стадион не связан с этим турниром.
         */
        STADIUM_NOT_LINKED,

        /**
         * Окно с указанными границами отсутствует в этом турнире на этом стадионе.
         */
        STADIUM_WINDOW_NOT_FOUND,

        /**
         * Реквизиты общей площадки может изменить её создатель.
         */
        STADIUM_OWNER_REQUIRED,

        /**
         * Площадка с такими реквизитами уже существует.
         */
        STADIUM_IDENTITY_CONFLICT
    }
}
