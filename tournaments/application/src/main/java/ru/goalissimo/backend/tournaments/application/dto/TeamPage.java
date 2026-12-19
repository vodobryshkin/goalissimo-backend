package ru.goalissimo.backend.tournaments.application.dto;

import java.util.List;

/**
 * Страница каталога команд.
 *
 * @param items команды на выбранной странице или пустой массив
 * @param page номер страницы с нуля
 * @param size запрошенный размер страницы
 * @param totalElements количество команд после поиска по всем страницам
 * @param totalPages количество страниц при запрошенном размере
 */
public record TeamPage(
        List<TeamSummary> items, int page, int size, long totalElements, int totalPages
) {
}
