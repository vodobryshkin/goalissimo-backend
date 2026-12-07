package ru.goalissimo.backend.tournaments.application.port.in;

import java.util.Map;
import ru.goalissimo.backend.tournaments.application.dto.DrawSnapshot;
import ru.goalissimo.backend.tournaments.application.exception.DrawStateException;
import ru.goalissimo.backend.tournaments.domain.exception.DrawRulesException;

/**
 * Входной порт подготовки и утверждения жеребьёвки организатором турнира.
 */
public interface TournamentDrawInPort {

    /**
     * Готовит новый черновик при отсутствии актуального и возвращает текущий при повторе.
     *
     * @param userId учётная запись организатора турнира
     * @param tournamentId идентификатор турнира
     * @param ratings рейтинги всех участников или пустой набор для жеребьёвки без корзин
     * @return черновик либо корзины для подтверждения
     * @throws DrawRulesException если турнир, число команд или рейтинги не допускают расчёт
     */
    DrawSnapshot start(long userId, long tournamentId, Map<Long, Integer> ratings);

    /**
     * Заменяет ещё не подтверждённый черновик новой версией жеребьёвки.
     *
     * @param userId учётная запись организатора
     * @param tournamentId идентификатор турнира
     * @param drawId идентификатор текущей версии
     * @param ratings рейтинги всех участников или пустой набор для жеребьёвки без корзин
     * @return новая версия черновика или корзин
     * @throws DrawStateException если версия устарела или результат уже подтверждён
     */
    DrawSnapshot redraw(long userId, long tournamentId, long drawId, Map<Long, Integer> ratings);

    /**
     * Возвращает последнее состояние жеребьёвки для просмотра организатором.
     *
     * @param userId учётная запись организатора турнира
     * @param tournamentId идентификатор турнира
     * @return последнее состояние жеребьёвки
     * @throws DrawStateException если жеребьёвка отсутствует
     */
    DrawSnapshot get(long userId, long tournamentId);

    /**
     * Подтверждает подготовленные корзины и формирует результат для просмотра.
     *
     * @param userId учётная запись организатора турнира
     * @param tournamentId идентификатор турнира
     * @param drawId идентификатор состояния из предпросмотра
     * @return черновик или уже подтверждённый результат при повторе
     * @throws DrawStateException если корзин нет или состояние устарело
     */
    DrawSnapshot confirmPots(long userId, long tournamentId, long drawId);

    /**
     * Утверждает черновик и возвращает сохранённый результат при повторе.
     *
     * @param userId учётная запись организатора турнира
     * @param tournamentId идентификатор турнира
     * @param drawId идентификатор черновика из предпросмотра
     * @return утверждённый результат жеребьёвки
     * @throws DrawStateException если состояние устарело или корзины ещё не подтверждены
     */
    DrawSnapshot confirm(long userId, long tournamentId, long drawId);
}
