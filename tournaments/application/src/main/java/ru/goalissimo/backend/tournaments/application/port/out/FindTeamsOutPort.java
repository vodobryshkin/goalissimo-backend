package ru.goalissimo.backend.tournaments.application.port.out;

import java.util.List;
import ru.goalissimo.backend.tournaments.application.dto.MyTeamSummary;
import ru.goalissimo.backend.tournaments.application.dto.TeamPage;

/** Выходной порт чтения каталога команд. */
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

    /**
     * Читает команды и подтверждённые связи пользователя с ними.
     *
     * @param userId идентификатор пользователя
     * @return команды с ролями пользователя
     */
    List<MyTeamSummary> findByUserId(long userId);
}
