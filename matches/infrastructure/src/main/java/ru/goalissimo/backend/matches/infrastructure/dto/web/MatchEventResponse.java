package ru.goalissimo.backend.matches.infrastructure.dto.web;

import ru.goalissimo.backend.matches.domain.model.MatchEventType;

/**
 * Событие опубликованного матча.
 *
 * @param id глобальный идентификатор события
 * @param playerId идентификатор игрока из профиля игрока или null для события без игрока
 * @param type гол, автогол, жёлтая карточка, второе предупреждение или прямая красная карточка
 * @param description сохранённое текстовое описание события
 */
public record MatchEventResponse(long id, Long playerId, MatchEventType type, String description) {
}
