package ru.goalissimo.backend.matches.domain.model;

/**
 * Зарегистрированное событие матча.
 *
 * @param id идентификатор события
 * @param matchId идентификатор матча
 * @param playerId идентификатор игрока или null
 * @param type тип события
 * @param description описание события
 */
public record MatchEvent(
        long id, long matchId, Long playerId, MatchEventType type, String description
) {
}
