package ru.goalissimo.backend.matches.infrastructure.dto.web;

import java.util.List;
import lombok.Data;

/**
 * Страница опубликованных матчей.
 */
@Data
public final class MatchPageResponse {

    /**
     * Матчи на выбранной странице или пустой массив.
     */
    private final List<MatchResponse> items;

    /**
     * Номер страницы с нуля.
     */
    private final int page;

    /**
     * Запрошенный размер страницы.
     */
    private final int size;

    /**
     * Количество матчей после поиска по всем страницам.
     */
    private final long totalElements;

    /**
     * Количество страниц при запрошенном размере.
     */
    private final int totalPages;
}
