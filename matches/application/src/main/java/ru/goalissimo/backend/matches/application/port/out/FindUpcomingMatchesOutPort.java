package ru.goalissimo.backend.matches.application.port.out;

import java.time.Instant;
import ru.goalissimo.backend.matches.application.dto.UpcomingMatchPage;

/**
 * Чтение опубликованных матчей из хранилища.
 */
@FunctionalInterface
public interface FindUpcomingMatchesOutPort {

    /**
     * Читает матчи с заданного момента включительно.
     *
     * @param from нижняя граница времени начала
     * @param query строка поиска по названию турнира или команды
     * @param page номер страницы с нуля
     * @param size размер страницы
     * @return страница матчей по возрастанию времени начала и идентификатора
     */
    UpcomingMatchPage findStartingFrom(Instant from, String query, int page, int size);
}
