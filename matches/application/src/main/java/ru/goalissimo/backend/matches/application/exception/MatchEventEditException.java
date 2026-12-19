package ru.goalissimo.backend.matches.application.exception;

import lombok.Getter;

/** Причина отказа в записи события. */
@Getter
public final class MatchEventEditException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** Коды ошибок записи события. */
    public enum Reason {
        MATCH_NOT_FOUND, MATCH_EVENT_NOT_FOUND, MATCH_EVENT_FORBIDDEN, MATCH_NOT_STARTED,
        INVALID_MATCH_EVENT, GOAL_PLAYER_REQUIRED, PLAYER_NOT_IN_MATCH_ROSTER
    }

    private final Reason reason;

    /**
     * Создаёт ошибку записи.
     *
     * @param reason причина отказа
     */
    public MatchEventEditException(Reason reason) {
        super(reason.name());
        this.reason = reason;
    }
}
