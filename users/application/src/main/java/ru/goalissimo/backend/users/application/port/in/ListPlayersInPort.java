package ru.goalissimo.backend.users.application.port.in;

import ru.goalissimo.backend.users.application.dto.PlayerPage;

/** Входной порт просмотра каталога игроков. */
@FunctionalInterface
public interface ListPlayersInPort {

    /**
     * Возвращает страницу зарегистрированных игроков.
     *
     * @param query часть имени или названия команды либо пустая строка
     * @param page номер страницы с нуля
     * @param size размер страницы
     * @return страница каталога
     */
    PlayerPage list(String query, int page, int size);
}
