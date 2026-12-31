package ru.goalissimo.backend.tournaments.application.dto;

import java.util.List;
import lombok.Data;

/** Страница общего каталога турниров. */
@Data
public final class TournamentPage {

    /** Турниры на выбранной странице или пустой массив. */
    private final List<TournamentSummary> items;

    /** Номер страницы с нуля. */
    private final int page;

    /** Запрошенный размер страницы. */
    private final int size;

    /** Количество турниров по всем страницам. */
    private final long totalElements;

    /** Количество страниц при запрошенном размере. */
    private final int totalPages;
}
