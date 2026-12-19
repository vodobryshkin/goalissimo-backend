package ru.goalissimo.backend.matches.domain.model;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.ToString;

/**
 * Зарегистрированное событие матча.
 */
@Getter
@EqualsAndHashCode
@ToString
@RequiredArgsConstructor
public final class MatchEvent {

    /**
     * Идентификатор события.
     */
    private final long id;

    /**
     * Идентификатор матча.
     */
    private final long matchId;

    /**
     * Идентификатор игрока или null.
     */
    private final Long playerId;

    /**
     * Тип события.
     */
    private final MatchEventType type;

    /**
     * Описание события.
     */
    private final String description;
}
