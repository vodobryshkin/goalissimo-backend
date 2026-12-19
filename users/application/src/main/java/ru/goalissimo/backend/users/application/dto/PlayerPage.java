package ru.goalissimo.backend.users.application.dto;

import java.util.List;
import lombok.Data;

/** Страница каталога игроков. */
@Data
public final class PlayerPage {

    /** Игроки на выбранной странице или пустой массив. */
    private final List<PlayerSummary> items;

    /** Номер страницы с нуля. */
    private final int page;

    /** Запрошенный размер страницы. */
    private final int size;

    /** Количество игроков после поиска по всем страницам. */
    private final long totalElements;

    /** Количество страниц при запрошенном размере. */
    private final int totalPages;
}
