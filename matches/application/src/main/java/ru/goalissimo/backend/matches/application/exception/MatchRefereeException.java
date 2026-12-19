package ru.goalissimo.backend.matches.application.exception;

import lombok.Getter;

/**
 * Отказ в назначении судьи.
 */
@Getter
public final class MatchRefereeException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * Причина отказа в назначении.
     */
    public enum Reason {
        MATCH_NOT_FOUND,
        MATCH_REFEREE_FORBIDDEN,
        REFEREE_NOT_FOUND,
        REFEREE_ROLE_REQUIRED
    }

    private final Reason reason;

    /**
     * Создаёт ошибку назначения.
     *
     * @param reason причина отказа
     */
    public MatchRefereeException(Reason reason) {
        super(reason.name());
        this.reason = reason;
    }
}
