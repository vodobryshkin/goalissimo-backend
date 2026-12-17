package ru.goalissimo.backend.matches.infrastructure.dto.web;

/**
 * Название и идентификатор турнира, команды или стадиона.
 *
 * @param id идентификатор
 * @param title название
 */
public record UpcomingMatchReference(long id, String title) {
}
