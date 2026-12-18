package ru.goalissimo.backend.matches.infrastructure.dto.web;

import java.util.List;

/**
 * Страница списка ближайших матчей.
 *
 * @param items матчи на странице
 * @param page номер страницы с нуля
 * @param size запрошенный размер страницы
 * @param totalElements количество ближайших матчей
 * @param totalPages количество страниц
 */
public record UpcomingMatchPageResponse(
        List<UpcomingMatchResponse> items, int page, int size, long totalElements, int totalPages
) {
}
