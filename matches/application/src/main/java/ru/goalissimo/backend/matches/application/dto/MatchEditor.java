package ru.goalissimo.backend.matches.application.dto;

/**
 * Пользователь, запрашивающий изменение данных матча.
 *
 * @param userId идентификатор пользователя
 * @param organizer наличие роли организатора
 * @param referee наличие роли судьи
 */
public record MatchEditor(long userId, boolean organizer, boolean referee) {
}
