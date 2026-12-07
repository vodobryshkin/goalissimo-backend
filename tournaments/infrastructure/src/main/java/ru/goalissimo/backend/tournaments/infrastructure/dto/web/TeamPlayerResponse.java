package ru.goalissimo.backend.tournaments.infrastructure.dto.web;

import lombok.Data;

/**
 * Футболист в составе или в списке доступных кандидатов.
 */
@Data
public final class TeamPlayerResponse {

    /**
     * Идентификатор футболиста.
     */
    private final long id;

    /**
     * Имя футболиста или логин, если имя отсутствует.
     */
    private final String displayName;
}
