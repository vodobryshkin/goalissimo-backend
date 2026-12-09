package ru.goalissimo.backend.tournaments.application.port.out;

import java.util.List;
import java.util.Optional;
import ru.goalissimo.backend.tournaments.application.dto.TeamDetails;
import ru.goalissimo.backend.tournaments.application.dto.TeamPlayer;

/**
 * Исходящий порт чтения и изменения списка футболистов команды.
 */
public interface TeamRosterOutPort {

    /**
     * Возвращает сведения о команде и блокирует её до конца операции с составом.
     *
     * @param teamId идентификатор команды
     * @return команда или пустой результат при её отсутствии
     */
    Optional<TeamDetails> lockTeam(long teamId);

    /**
     * Проверяет подтверждённую связь тренера с командой.
     *
     * @param teamId идентификатор команды
     * @param userId учётная запись тренера
     * @return признак подтверждённой связи
     */
    boolean isConfirmedCoach(long teamId, long userId);

    /**
     * Возвращает футболистов в составе команды или доступных для добавления в неё.
     *
     * @param teamId идентификатор команды
     * @param assigned true для футболистов в составе, false для доступных кандидатов
     * @return список футболистов, который может быть пустым
     */
    List<TeamPlayer> findPlayers(long teamId, boolean assigned);

    /**
     * Проверяет существование профиля футболиста.
     *
     * @param playerId идентификатор футболиста
     * @return признак существования
     */
    boolean playerExists(long playerId);

    /**
     * Добавляет связь команды с футболистом, если она отсутствует.
     *
     * @param teamId идентификатор команды
     * @param playerId идентификатор футболиста
     */
    void addPlayer(long teamId, long playerId);

    /**
     * Удаляет указанную связь команды с футболистом, если она существует.
     *
     * @param teamId идентификатор команды
     * @param playerId идентификатор футболиста
     */
    void removePlayer(long teamId, long playerId);
}
