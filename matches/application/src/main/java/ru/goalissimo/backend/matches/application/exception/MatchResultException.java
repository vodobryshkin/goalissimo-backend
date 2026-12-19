package ru.goalissimo.backend.matches.application.exception;

import lombok.Getter;

/** Причина отказа в фиксации результата. */
@Getter
public final class MatchResultException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** Коды ошибок фиксации результата. */
    public enum Reason {
        MATCH_NOT_FOUND,
        MATCH_RESULT_FORBIDDEN,
        MATCH_NOT_ENDED,
        INVALID_MATCH_SCORE,
        MATCH_SCORE_OUTCOME_MISMATCH,
        MATCH_GOAL_TEAM_UNRESOLVED,
        MATCH_RESULT_SCORE_MISMATCH
    }

    private final Reason reason;

    /** Создаёт ошибку с указанной причиной отказа. */
    public MatchResultException(Reason reason) {
        super(reason.name());
        this.reason = reason;
    }
}
