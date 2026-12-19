package ru.goalissimo.backend.tournaments.application.dto;

import java.util.List;
import lombok.Data;

/** Страница турниров текущего пользователя. */
@Data
public final class MyTournamentPage {

    /** Турниры на выбранной странице или пустой массив. */
    private final List<MyTournamentSummary> items;

    /** Номер страницы с нуля. */
    private final int page;

    /** Запрошенный размер страницы. */
    private final int size;

    /** Количество связанных турниров по всем страницам. */
    private final long totalElements;

    /** Количество страниц при запрошенном размере. */
    private final int totalPages;
}
