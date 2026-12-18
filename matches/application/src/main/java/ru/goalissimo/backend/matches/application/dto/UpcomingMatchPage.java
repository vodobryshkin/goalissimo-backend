package ru.goalissimo.backend.matches.application.dto;

import java.util.List;

/**
 * Страница ближайших матчей.
 *
 * @param items матчи на странице
 * @param page номер страницы с нуля
 * @param size запрошенный размер страницы
 * @param totalElements количество подходящих матчей
 * @param totalPages количество страниц
 */
public record UpcomingMatchPage(
        List<UpcomingMatch> items, int page, int size, long totalElements, int totalPages
) {
}
