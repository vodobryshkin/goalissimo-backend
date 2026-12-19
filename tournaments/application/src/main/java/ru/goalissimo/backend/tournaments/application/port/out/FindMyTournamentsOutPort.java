package ru.goalissimo.backend.tournaments.application.port.out;

import ru.goalissimo.backend.tournaments.application.dto.MyTournamentPage;

/** Порт чтения турниров с учётом связей пользователя. */
@FunctionalInterface
public interface FindMyTournamentsOutPort {

    /**
     * Читает страницу турниров по участию, владению или назначению судьёй.
     *
     * @param userId идентификатор пользователя
     * @param page номер страницы с нуля
     * @param size размер страницы
     * @return страница без дубликатов турниров
     */
    MyTournamentPage findByUserId(long userId, int page, int size);
}
