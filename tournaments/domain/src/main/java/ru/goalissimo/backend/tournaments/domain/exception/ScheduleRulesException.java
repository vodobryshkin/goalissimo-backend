package ru.goalissimo.backend.tournaments.domain.exception;

import java.io.Serial;
import lombok.Getter;

/**
 * Отклоняет построение расписания.
 */
@Getter
public final class ScheduleRulesException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    private final Reason reason;

    /**
     * Создаёт исключение по причине отказа.
     *
     * @param reason причина отказа
     */
    public ScheduleRulesException(Reason reason) {
        super(reason.name());
        this.reason = reason;
    }

    /**
     * Причины отказа построения расписания.
     */
    public enum Reason {

        /**
         * Продолжительность матча не является положительной.
         */
        INVALID_MATCH_DURATION,

        /**
         * Доступные окна не вмещают все матчи.
         */
        SCHEDULE_CONFLICT,

        /**
         * Исчерпан бюджет перебора вариантов размещения.
         */
        SCHEDULE_SEARCH_LIMIT,

        /**
         * Матч выходит за границы доступного окна стадиона.
         */
        SCHEDULE_OUTSIDE_STADIUM_WINDOW,

        /**
         * На стадионе уже идёт другой матч.
         */
        SCHEDULE_STADIUM_BUSY,

        /**
         * Одна из команд уже играет в другом матче.
         */
        SCHEDULE_TEAM_BUSY
    }
}
