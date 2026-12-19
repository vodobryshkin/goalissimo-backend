package ru.goalissimo.backend.matches.infrastructure.dto.web;

import lombok.Data;
import ru.goalissimo.backend.matches.domain.model.MatchEventType;

/**
 * Событие опубликованного матча.
 */
@Data
public final class MatchEventResponse {

    /**
     * Глобальный идентификатор события.
     */
    private final long id;

    /**
     * Идентификатор игрока из профиля игрока или null для события без игрока.
     */
    private final Long playerId;

    /**
     * Гол, автогол, жёлтая карточка, второе предупреждение или прямая красная карточка.
     */
    private final MatchEventType type;

    /**
     * Сохранённое текстовое описание события.
     */
    private final String description;
}
