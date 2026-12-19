package ru.goalissimo.backend.matches.application.dto;

import java.util.List;
import lombok.Data;

/**
 * Страница опубликованных матчей.
 */
@Data
public final class MatchPage {

    /**
     * Матчи на странице.
     */
    private final List<MatchDetails> items;

    /**
     * Номер страницы с нуля.
     */
    private final int page;

    /**
     * Запрошенный размер страницы.
     */
    private final int size;

    /**
     * Количество подходящих матчей.
     */
    private final long totalElements;

    /**
     * Количество страниц.
     */
    private final int totalPages;
}
