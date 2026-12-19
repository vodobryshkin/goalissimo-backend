package ru.goalissimo.backend.tournaments.application.dto;

import java.util.List;
import lombok.Data;

/**
 * Страница каталога команд.
 */
@Data
public final class TeamPage {

    /** Команды на выбранной странице или пустой массив. */
    private final List<TeamSummary> items;

    /** Номер страницы с нуля. */
    private final int page;

    /** Запрошенный размер страницы. */
    private final int size;

    /** Количество команд после поиска по всем страницам. */
    private final long totalElements;

    /** Количество страниц при запрошенном размере. */
    private final int totalPages;
}
