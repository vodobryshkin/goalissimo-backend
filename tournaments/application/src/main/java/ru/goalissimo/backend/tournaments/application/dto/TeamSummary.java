package ru.goalissimo.backend.tournaments.application.dto;

/**
 * Краткие сведения о команде для каталога.
 *
 * @param id идентификатор команды
 * @param title название команды
 * @param logoLink ссылка на логотип или null
 */
public record TeamSummary(long id, String title, String logoLink) {
}
