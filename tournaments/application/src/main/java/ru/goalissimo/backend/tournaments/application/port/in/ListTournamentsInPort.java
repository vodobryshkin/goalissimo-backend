package ru.goalissimo.backend.tournaments.application.port.in;

import ru.goalissimo.backend.tournaments.application.dto.TournamentPage;

/** Входной порт просмотра общего каталога турниров. */
@FunctionalInterface
public interface ListTournamentsInPort {

    /**
     * Возвращает страницу каталога турниров.
     *
     * @param page номер страницы с нуля
     * @param size размер страницы
     * @return страница каталога
     */
    TournamentPage list(int page, int size);
}
