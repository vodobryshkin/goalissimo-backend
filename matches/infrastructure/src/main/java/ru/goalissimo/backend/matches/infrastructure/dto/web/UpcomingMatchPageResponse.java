package ru.goalissimo.backend.matches.infrastructure.dto.web;

import java.util.List;

/**
 * Страница списка ближайших матчей.
 *
 * @param items матчи на выбранной странице или пустой массив
 * @param page номер страницы с нуля
 * @param size запрошенный размер страницы
 * @param totalElements количество матчей после поиска по всем страницам
 * @param totalPages количество страниц при запрошенном размере
 */
public record UpcomingMatchPageResponse(
        List<UpcomingMatchResponse> items, int page, int size, long totalElements, int totalPages
) {
}
