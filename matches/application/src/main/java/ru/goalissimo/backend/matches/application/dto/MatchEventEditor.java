package ru.goalissimo.backend.matches.application.dto;

/**
 * Пользователь, запрашивающий запись события.
 *
 * @param userId идентификатор пользователя
 * @param organizer наличие роли организатора
 * @param referee наличие роли судьи
 */
public record MatchEventEditor(long userId, boolean organizer, boolean referee) {
}
