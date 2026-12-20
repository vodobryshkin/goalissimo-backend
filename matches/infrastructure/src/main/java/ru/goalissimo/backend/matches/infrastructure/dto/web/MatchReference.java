package ru.goalissimo.backend.matches.infrastructure.dto.web;

import lombok.Data;

/**
 * Название и идентификатор турнира, команды или стадиона.
 */
@Data
public final class MatchReference {

    /**
     * Идентификатор.
     */
    private final long id;

    /**
     * Название.
     */
    private final String title;
}
