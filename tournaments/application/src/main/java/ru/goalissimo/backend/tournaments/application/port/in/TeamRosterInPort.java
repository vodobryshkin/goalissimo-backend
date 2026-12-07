package ru.goalissimo.backend.tournaments.application.port.in;

import ru.goalissimo.backend.tournaments.application.dto.TeamRosterResult;
import ru.goalissimo.backend.tournaments.application.exception.TeamManagementException;

/**
 * Входной порт управления текущим составом команды.
 */
public interface TeamRosterInPort {

    /**
     * Возвращает состав и доступных футболистов подтверждённому тренеру.
     *
     * @param userId учётная запись тренера
     * @param teamId идентификатор команды
     * @return команда и списки футболистов, которые могут быть пустыми
     * @throws TeamManagementException если нет команды или подтверждённой связи с тренером
     */
    TeamRosterResult get(long userId, long teamId);

    /**
     * Добавляет футболиста. Повтор возвращает текущий состав без дублей.
     *
     * @param userId учётная запись тренера
     * @param teamId идентификатор команды
     * @param playerId идентификатор футболиста
     * @return обновлённый состав и доступные футболисты
     * @throws TeamManagementException если нет команды, футболиста или права тренера
     */
    TeamRosterResult add(long userId, long teamId, long playerId);

    /**
     * Убирает связь футболиста с командой. Повтор возвращает текущий состав.
     *
     * @param userId учётная запись тренера
     * @param teamId идентификатор команды
     * @param playerId идентификатор футболиста
     * @return обновлённый состав и доступные футболисты
     * @throws TeamManagementException если нет команды или права тренера
     */
    TeamRosterResult remove(long userId, long teamId, long playerId);
}
