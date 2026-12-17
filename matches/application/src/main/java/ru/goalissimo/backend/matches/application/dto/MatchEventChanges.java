package ru.goalissimo.backend.matches.application.dto;

import ru.goalissimo.backend.matches.domain.model.MatchEventType;

/**
 * Поля для создания или частичного изменения события.
 *
 * @param playerId игрок или null
 * @param playerSpecified передано ли поле игрока, в том числе со значением null
 * @param type тип события или null, если не передан
 * @param description описание или null, если не передано
 */
public record MatchEventChanges(
        Long playerId, boolean playerSpecified, MatchEventType type, String description
) {
}
