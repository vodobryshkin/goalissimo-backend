package ru.goalissimo.backend.tournaments.application.port.out;

import ru.goalissimo.backend.tournaments.application.dto.TeamPage;

/** Выходной порт чтения каталога команд. */
@FunctionalInterface
public interface FindTeamsOutPort {

    /**
     * Ищет команды по названию и возвращает запрошенную страницу.
     *
     * @param title часть названия или пустая строка
     * @param page номер страницы с нуля
     * @param size размер страницы
     * @return страница каталога
     */
    TeamPage findByTitle(String title, int page, int size);
}
