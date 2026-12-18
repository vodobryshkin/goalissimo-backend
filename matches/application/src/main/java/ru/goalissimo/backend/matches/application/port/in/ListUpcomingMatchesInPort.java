package ru.goalissimo.backend.matches.application.port.in;

import ru.goalissimo.backend.matches.application.dto.UpcomingMatchPage;

/**
 * Просмотр ближайших опубликованных матчей.
 */
@FunctionalInterface
public interface ListUpcomingMatchesInPort {

    /**
     * Возвращает опубликованные матчи, начало которых не раньше текущего момента.
     *
     * @param query строка поиска по названию турнира или команды
     * @param page номер страницы с нуля
     * @param size размер страницы
     * @return страница матчей по возрастанию времени начала и идентификатора
     */
    UpcomingMatchPage list(String query, int page, int size);
}
