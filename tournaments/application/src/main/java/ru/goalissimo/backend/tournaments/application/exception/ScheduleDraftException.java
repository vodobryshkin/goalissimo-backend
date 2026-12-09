package ru.goalissimo.backend.tournaments.application.exception;

import java.io.Serial;
import lombok.Getter;

/**
 * Отклоняет операцию с отсутствующим либо устаревшим черновиком.
 */
@Getter
public final class ScheduleDraftException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    private final Reason reason;

    /**
     * Создаёт отказ на основе причины.
     *
     * @param reason причина отказа
     */
    public ScheduleDraftException(Reason reason) {
        super(reason.name());
        this.reason = reason;
    }

    /**
     * Причины отказа в работе с черновиком расписания.
     */
    public enum Reason {

        /**
         * У турнира нет черновика.
         */
        SCHEDULE_DRAFT_NOT_FOUND,

        /**
         * Идентификатор относится к предыдущей версии черновика.
         */
        SCHEDULE_DRAFT_STALE,

        /**
         * Матча нет в текущем черновике.
         */
        SCHEDULE_DRAFT_MATCH_NOT_FOUND,

        /**
         * Стадион не связан с турниром.
         */
        SCHEDULE_DRAFT_STADIUM_NOT_LINKED
    }
}
