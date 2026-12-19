package ru.goalissimo.backend.matches.application.dto;

import lombok.Data;
import ru.goalissimo.backend.matches.domain.model.MatchEventType;

/**
 * Поля для создания или частичного изменения события.
 */
@Data
public final class MatchEventChanges {

    /**
     * Игрок или null.
     */
    private final Long playerId;

    /**
     * Передано ли поле игрока, в том числе со значением null.
     */
    private final boolean playerSpecified;

    /**
     * Тип события или null, если не передан.
     */
    private final MatchEventType type;

    /**
     * Описание или null, если не передано.
     */
    private final String description;
}
