package ru.goalissimo.backend.tournaments.application.port.in;

import ru.goalissimo.backend.tournaments.application.dto.MyTournamentPage;

/** Входной порт просмотра турниров пользователя. */
@FunctionalInterface
public interface ListMyTournamentsInPort {

    /**
     * Возвращает страницу связанных турниров.
     *
     * @param userId идентификатор пользователя
     * @param page номер страницы с нуля
     * @param size размер страницы
     * @return страница турниров пользователя
     */
    MyTournamentPage list(long userId, int page, int size);
}
