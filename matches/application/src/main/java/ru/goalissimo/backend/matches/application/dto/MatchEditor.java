package ru.goalissimo.backend.matches.application.dto;

import lombok.Data;

/**
 * Пользователь, запрашивающий изменение данных матча.
 */
@Data
public final class MatchEditor {

    /**
     * Идентификатор пользователя.
     */
    private final long userId;

    /**
     * Наличие роли организатора.
     */
    private final boolean organizer;

    /**
     * Наличие роли судьи.
     */
    private final boolean referee;
}
