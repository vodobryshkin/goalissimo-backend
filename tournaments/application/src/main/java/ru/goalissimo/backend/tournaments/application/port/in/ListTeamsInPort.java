package ru.goalissimo.backend.tournaments.application.port.in;

import java.util.List;
import ru.goalissimo.backend.tournaments.application.dto.MyTeamSummary;
import ru.goalissimo.backend.tournaments.application.dto.TeamPage;

/** Входной порт просмотра каталога команд. */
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

    /**
     * Возвращает текущие команды игрока и подтверждённые команды тренера.
     *
     * @param userId идентификатор пользователя
     * @return связанные команды с ролями пользователя
     */
    List<MyTeamSummary> listMine(long userId);
}
