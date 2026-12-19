package ru.goalissimo.backend.tournaments.application.port.in;

import ru.goalissimo.backend.tournaments.application.dto.TeamPage;

/** Входной порт просмотра каталога команд. */
@FunctionalInterface
public interface ListTeamsInPort {

    /**
     * Возвращает страницу команд с поиском по названию.
     *
     * @param query часть названия или пустая строка
     * @param page номер страницы с нуля
     * @param size размер страницы
     * @return страница каталога
     */
    TeamPage list(String query, int page, int size);
}
