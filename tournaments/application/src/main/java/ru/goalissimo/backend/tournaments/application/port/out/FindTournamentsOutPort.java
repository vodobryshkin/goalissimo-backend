package ru.goalissimo.backend.tournaments.application.port.out;

import ru.goalissimo.backend.tournaments.application.dto.TournamentPage;

/** Порт чтения общего каталога турниров. */
@FunctionalInterface
public interface FindTournamentsOutPort {

    /**
     * Читает страницу турниров по убыванию даты начала и идентификатора.
     *
     * @param page номер страницы с нуля
     * @param size размер страницы
     * @return страница каталога
     */
    TournamentPage findAll(int page, int size);
}
