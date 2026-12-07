package ru.goalissimo.backend.tournaments.application.exception;

import java.io.Serial;
import lombok.Getter;

/**
 * Отклоняет доступ к расписанию или генерацию без жеребьёвки.
 */
@Getter
public final class ScheduleAccessException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    private final Reason reason;

    /**
     * Создаёт исключение по причине отказа.
     *
     * @param reason причина отказа
     */
    public ScheduleAccessException(Reason reason) {
        super(reason.name());
        this.reason = reason;
    }

    /**
     * Причины отказа в работе с расписанием.
     */
    public enum Reason {

        /**
         * Пользователь не является организатором или участником турнира.
         */
        SCHEDULE_ACCESS_DENIED,

        /**
         * Турнир ещё не имеет утверждённой жеребьёвки.
         */
        SCHEDULE_DRAW_REQUIRED
    }
}
