package ru.goalissimo.backend.users.application.port.out;

import ru.goalissimo.backend.users.application.dto.PlayerPage;

/** Выходной порт чтения каталога игроков. */
@FunctionalInterface
public interface FindPlayersOutPort {

    /**
     * Ищет игроков с действующей ролью и профилем.
     *
     * @param query часть отображаемого имени или названия команды либо пустая строка
     * @param page номер страницы с нуля
     * @param size размер страницы
     * @return страница каталога
     */
    PlayerPage find(String query, int page, int size);
}
